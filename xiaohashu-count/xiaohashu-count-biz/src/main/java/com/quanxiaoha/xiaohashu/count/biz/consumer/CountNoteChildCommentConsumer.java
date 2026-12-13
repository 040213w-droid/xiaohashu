package com.quanxiaoha.xiaohashu.count.biz.consumer;

import com.github.phantomthief.collection.BufferTrigger;
import com.google.common.collect.Lists;
import com.quanxiaoha.framework.common.util.JsonUtils;
import com.quanxiaoha.xiaohashu.count.biz.constant.MQConstants;
import com.quanxiaoha.xiaohashu.count.biz.constant.RedisKeyConstants;
import com.quanxiaoha.xiaohashu.count.biz.domain.mapper.CommentDOMapper;
import com.quanxiaoha.xiaohashu.count.biz.enums.CommentLevelEnum;
import com.quanxiaoha.xiaohashu.count.biz.model.dto.CountPublishCommentMqDTO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 计数服务：更新一级评论下的子评论总数。
 *
 * <p>与笔记评论总数消费者使用不同 consumerGroup，因此两者都会收到
 * {@code CountNoteCommentTopic}。本消费者只过滤二级评论并按 parentId 聚合，
 * 写库完成后再通知评论服务重新计算这些一级评论的热度。</p>
 */
@Component
@Slf4j
@RocketMQMessageListener(
        consumerGroup = "xiaohashu_group_child_comment_total" + MQConstants.TOPIC_COUNT_NOTE_COMMENT,
        topic = MQConstants.TOPIC_COUNT_NOTE_COMMENT)
public class CountNoteChildCommentConsumer implements RocketMQListener<String> {

    @Resource
    private CommentDOMapper commentDOMapper;
    @Resource
    private RedisTemplate<String, Object> redisTemplate;
    @Resource
    private RocketMQTemplate rocketMQTemplate;

    private final BufferTrigger<String> bufferTrigger = BufferTrigger.<String>batchBlocking()
            .bufferSize(50000) // 缓存队列的最大容量
            .batchSize(1000) // 一批次最多聚合 1000 条
            .linger(Duration.ofSeconds(1)) // 1 秒聚合一次
            .setConsumerEx(this::consumeMessage)
            .build();

    @Override
    public void onMessage(String body) {
        // 往 BufferTrigger 中添加元素，由其按数量或时间触发批量消费。
        bufferTrigger.enqueue(body);
    }

    private void consumeMessage(List<String> bodies) {
        log.info("==> 【二级评论总数更新】聚合消息, size: {}", bodies.size());
        List<CountPublishCommentMqDTO> messages = Lists.newArrayList();
        for (String body : bodies) {
            try {
                messages.addAll(JsonUtils.parseList(body, CountPublishCommentMqDTO.class));
            } catch (Exception ex) {
                log.error("解析二级评论计数消息失败: {}", body, ex);
            }
        }

        // 过滤出二级评论，并按 parentId 分组。
        Map<Long, List<CountPublishCommentMqDTO>> groupMap = messages.stream()
                .filter(message -> Objects.equals(message.getLevel(), CommentLevelEnum.TWO.getCode()))
                .filter(message -> message.getParentId() != null)
                .collect(Collectors.groupingBy(CountPublishCommentMqDTO::getParentId));
        if (groupMap.isEmpty()) {
            return;
        }

        for (Map.Entry<Long, List<CountPublishCommentMqDTO>> entry : groupMap.entrySet()) {
            Long parentId = entry.getKey();
            int count = entry.getValue().size();
            String key = RedisKeyConstants.buildCountCommentKey(parentId);
            if (Boolean.TRUE.equals(redisTemplate.hasKey(key))) {
                redisTemplate.opsForHash().increment(key,
                        RedisKeyConstants.FIELD_CHILD_COMMENT_TOTAL, count);
            }
            commentDOMapper.updateChildCommentTotal(parentId, count);
        }

        // 子评论数参与热度计算，写库成功后将去重后的一级评论 ID 发给评论服务。
        Set<Long> parentIds = groupMap.keySet();
        rocketMQTemplate.convertAndSend(MQConstants.TOPIC_COMMENT_HEAT_UPDATE,
                JsonUtils.toJsonString(parentIds));
    }
}
