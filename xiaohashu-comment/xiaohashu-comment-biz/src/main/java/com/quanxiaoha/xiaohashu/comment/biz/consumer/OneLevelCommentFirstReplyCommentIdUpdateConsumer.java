package com.quanxiaoha.xiaohashu.comment.biz.consumer;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.RandomUtil;
import com.github.phantomthief.collection.BufferTrigger;
import com.google.common.collect.Lists;
import com.quanxiaoha.framework.common.util.JsonUtils;
import com.quanxiaoha.xiaohashu.comment.biz.constant.MQConstants;
import com.quanxiaoha.xiaohashu.comment.biz.constant.RedisKeyConstants;
import com.quanxiaoha.xiaohashu.comment.biz.domain.dataobject.CommentDO;
import com.quanxiaoha.xiaohashu.comment.biz.domain.mapper.CommentDOMapper;
import com.quanxiaoha.xiaohashu.comment.biz.enums.CommentLevelEnum;
import com.quanxiaoha.xiaohashu.comment.biz.model.dto.CountPublishCommentMqDTO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

/**
 * 更新一级评论的 first_reply_comment_id 字段值。
 *
 * <p>一级评论冗余最早回复 ID 后，列表查询只需批量查询这些 ID，
 * 无需对每条一级评论再执行一次“最早二级评论”SQL。</p>
 */
@Component
@Slf4j
@RocketMQMessageListener(
        consumerGroup = "xiaohashu_group_first_reply_comment_id" + MQConstants.TOPIC_COUNT_NOTE_COMMENT,
        topic = MQConstants.TOPIC_COUNT_NOTE_COMMENT)
public class OneLevelCommentFirstReplyCommentIdUpdateConsumer implements RocketMQListener<String> {

    @Resource
    private RedisTemplate<String, Object> redisTemplate;
    @Resource
    private CommentDOMapper commentDOMapper;
    @Resource(name = "taskExecutor")
    private ThreadPoolTaskExecutor threadPoolTaskExecutor;

    private final BufferTrigger<String> bufferTrigger = BufferTrigger.<String>batchBlocking()
            .bufferSize(50000) // 缓存队列的最大容量
            .batchSize(1000) // 一批次最多聚合 1000 条
            .linger(Duration.ofSeconds(1)) // 1 秒聚合一次
            .setConsumerEx(this::consumeMessage)
            .build();

    @Override
    public void onMessage(String body) {
        // 往 BufferTrigger 中添加元素。
        bufferTrigger.enqueue(body);
    }

    private void consumeMessage(List<String> bodies) {
        log.info("==> 【一级评论 first_reply_comment_id 更新】聚合消息, size: {}", bodies.size());
        List<CountPublishCommentMqDTO> messages = Lists.newArrayList();
        for (String body : bodies) {
            try {
                messages.addAll(JsonUtils.parseList(body, CountPublishCommentMqDTO.class));
            } catch (Exception ex) {
                log.error("解析最早回复 ID 消息失败: {}", body, ex);
            }
        }

        // 过滤出二级评论的 parent_id（即一级评论 ID），并去重。
        List<Long> parentIds = messages.stream()
                .filter(message -> Objects.equals(message.getLevel(), CommentLevelEnum.TWO.getCode()))
                .filter(message -> message.getDelta() == null || message.getDelta() > 0)
                .map(CountPublishCommentMqDTO::getParentId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (CollUtil.isEmpty(parentIds)) {
            return;
        }

        // 批量查询 Redis，命中表示该一级评论已经有最早回复 ID，无需再次访问数据库。
        List<String> keys = parentIds.stream()
                .map(RedisKeyConstants::buildHaveFirstReplyCommentKey)
                .toList();
        List<Object> values = redisTemplate.opsForValue().multiGet(keys);
        List<Long> missingCommentIds = Lists.newArrayList();
        for (int i = 0; i < parentIds.size(); i++) {
            if (values == null || values.get(i) == null) {
                missingCommentIds.add(parentIds.get(i));
            }
        }
        if (CollUtil.isEmpty(missingCommentIds)) {
            return;
        }

        List<CommentDO> comments = commentDOMapper.selectByCommentIds(missingCommentIds);
        if (CollUtil.isEmpty(comments)) {
            return;
        }

        // 数据库已经存在最早回复 ID 的评论，只需异步补上 Redis 标识。
        List<Long> needSyncCommentIds = comments.stream()
                .filter(comment -> comment.getFirstReplyCommentId() != null
                        && comment.getFirstReplyCommentId() != 0L)
                .map(CommentDO::getId)
                .toList();
        if (CollUtil.isNotEmpty(needSyncCommentIds)) {
            threadPoolTaskExecutor.submit(() -> sync2Redis(needSyncCommentIds));
        }

        // 值为 0（或旧数据为 null）时，查询并写入该一级评论最早回复的评论 ID。
        comments.stream()
                .filter(comment -> comment.getFirstReplyCommentId() == null
                        || comment.getFirstReplyCommentId() == 0L)
                .forEach(comment -> {
                    CommentDO earliest = commentDOMapper.selectEarliestByParentId(comment.getId());
                    if (earliest == null) {
                        return;
                    }
                    commentDOMapper.updateFirstReplyCommentIdByPrimaryKey(earliest.getId(), comment.getId());
                    threadPoolTaskExecutor.submit(() -> sync2Redis(List.of(comment.getId())));
                });
    }

    /** 使用 Redis Pipeline 批量写入标识，并设置 5 小时以内的随机过期时间。 */
    private void sync2Redis(List<Long> commentIds) {
        if (CollUtil.isEmpty(commentIds)) {
            return;
        }
        ValueOperations<String, Object> valueOperations = redisTemplate.opsForValue();
        redisTemplate.executePipelined((RedisCallback<Object>) connection -> {
            commentIds.forEach(commentId -> valueOperations.set(
                    RedisKeyConstants.buildHaveFirstReplyCommentKey(commentId),
                    1,
                    RandomUtil.randomInt(1, 5 * 60 * 60 + 1),
                    TimeUnit.SECONDS));
            return null;
        });
    }
}
