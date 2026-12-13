package com.quanxiaoha.xiaohashu.comment.biz.consumer;

import com.github.phantomthief.collection.BufferTrigger;
import com.google.common.collect.Sets;
import com.quanxiaoha.framework.common.util.JsonUtils;
import com.quanxiaoha.xiaohashu.comment.biz.constant.MQConstants;
import com.quanxiaoha.xiaohashu.comment.biz.domain.dataobject.CommentDO;
import com.quanxiaoha.xiaohashu.comment.biz.domain.mapper.CommentDOMapper;
import com.quanxiaoha.xiaohashu.comment.biz.enums.CommentLevelEnum;
import com.quanxiaoha.xiaohashu.comment.biz.model.bo.CommentHeatBO;
import com.quanxiaoha.xiaohashu.comment.biz.constant.RedisKeyConstants;
import com.quanxiaoha.xiaohashu.comment.biz.util.HeatCalculator;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scripting.support.ResourceScriptSource;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 评论热度值更新消费者。
 *
 * <p>计数服务只发送“发生变化的一级评论 ID”，评论服务在批量窗口内再次去重，
 * 然后统一查询点赞数、子评论数和创建时间并计算热度，避免每条计数消息都更新数据库。</p>
 */
@Component
@Slf4j
@RocketMQMessageListener(
        consumerGroup = "xiaohashu_group_" + MQConstants.TOPIC_COMMENT_HEAT_UPDATE,
        topic = MQConstants.TOPIC_COMMENT_HEAT_UPDATE)
public class CommentHeatUpdateConsumer implements RocketMQListener<String> {

    @Resource
    private CommentDOMapper commentDOMapper;
    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    private final BufferTrigger<String> bufferTrigger = BufferTrigger.<String>batchBlocking()
            .bufferSize(50000) // 缓存队列的最大容量
            .batchSize(300) // 一批次最多聚合 300 条
            .linger(Duration.ofSeconds(2)) // 2 秒聚合一次
            .setConsumerEx(this::consumeMessage)
            .build();

    @Override
    public void onMessage(String body) {
        // 往 BufferTrigger 中添加元素。
        bufferTrigger.enqueue(body);
    }

    private void consumeMessage(List<String> bodies) {
        log.info("==> 【评论热度值更新】聚合消息, size: {}", bodies.size());
        Set<Long> commentIds = Sets.newHashSet();
        for (String body : bodies) {
            try {
                commentIds.addAll(JsonUtils.parseSet(body, Long.class));
            } catch (Exception ex) {
                log.error("解析评论热度消息失败: {}", body, ex);
            }
        }
        if (commentIds.isEmpty()) {
            return;
        }

        // 评论列表只对一级评论按热度排序，二级评论无需计算热度值。
        List<CommentDO> commentDOS = commentDOMapper.selectByCommentIds(commentIds.stream().toList()).stream()
                .filter(comment -> Objects.equals(comment.getLevel(), CommentLevelEnum.ONE.getCode().byteValue()))
                .toList();
        if (commentDOS.isEmpty()) {
            return;
        }

        List<Long> ids = new ArrayList<>();
        List<CommentHeatBO> commentHeatBOS = new ArrayList<>();
        commentDOS.forEach(comment -> {
            long likeTotal = Objects.requireNonNullElse(comment.getLikeTotal(), 0L);
            long childCommentTotal = Objects.requireNonNullElse(comment.getChildCommentTotal(), 0L);
            ids.add(comment.getId());
            commentHeatBOS.add(CommentHeatBO.builder()
                    .id(comment.getId())
                    .heat(HeatCalculator.calculateHeat(likeTotal, childCommentTotal).doubleValue())
                    .noteId(comment.getNoteId())
                    .build());
        });

        int count = commentDOMapper.batchUpdateHeatByCommentIds(ids, commentHeatBOS);
        if (count == 0) {
            return;
        }
        updateRedisHotComments(commentHeatBOS);
    }

    /** 执行教程的 Lua 脚本，按笔记更新热点评论 ZSet。 */
    private void updateRedisHotComments(List<CommentHeatBO> commentHeatBOList) {
        Map<Long, List<CommentHeatBO>> noteIdAndBOListMap = commentHeatBOList.stream()
                .filter(commentHeatBO -> commentHeatBO.getHeat() != null && commentHeatBO.getHeat() > 0)
                .collect(Collectors.groupingBy(CommentHeatBO::getNoteId));

        noteIdAndBOListMap.forEach((noteId, commentHeatBOS) -> {
            String key = RedisKeyConstants.buildCommentListKey(noteId);
            DefaultRedisScript<Long> script = new DefaultRedisScript<>();
            script.setScriptSource(new ResourceScriptSource(
                    new ClassPathResource("/lua/update_hot_comments.lua")));
            script.setResultType(Long.class);

            List<Object> args = new ArrayList<>();
            commentHeatBOS.forEach(commentHeatBO -> {
                args.add(commentHeatBO.getId());
                args.add(commentHeatBO.getHeat());
            });
            redisTemplate.execute(script, Collections.singletonList(key), args.toArray());
        });
    }
}
