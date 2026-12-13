package com.quanxiaoha.xiaohashu.comment.biz.consumer;

import com.google.common.util.concurrent.RateLimiter;
import com.quanxiaoha.framework.common.util.JsonUtils;
import com.quanxiaoha.xiaohashu.comment.biz.constant.MQConstants;
import com.quanxiaoha.xiaohashu.comment.biz.domain.dataobject.CommentLikeDO;
import com.quanxiaoha.xiaohashu.comment.biz.domain.mapper.CommentLikeDOMapper;
import com.quanxiaoha.xiaohashu.comment.biz.model.dto.LikeUnlikeCommentMqDTO;
import jakarta.annotation.PreDestroy;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeOrderlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerOrderly;
import org.apache.rocketmq.client.exception.MQClientException;
import org.apache.rocketmq.common.consumer.ConsumeFromWhere;
import org.apache.rocketmq.common.protocol.heartbeat.MessageModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/** 批量处理评论点赞：合并同一用户的连续操作后批量写库，数据库唯一索引负责最终幂等。 */
@Component
@Slf4j
public class CommentLikeConsumer {
    @Value("${rocketmq.name-server}")
    private String namesrvAddr;
    @Resource private CommentLikeDOMapper commentLikeDOMapper;
    @Resource private TransactionTemplate transactionTemplate;

    private final RateLimiter rateLimiter = RateLimiter.create(5000);
    private DefaultMQPushConsumer consumer;

    @Bean(name = "commentLikeBatchConsumer")
    public DefaultMQPushConsumer mqPushConsumer() throws MQClientException {
        consumer = new DefaultMQPushConsumer("xiaohashu_group_" + MQConstants.TOPIC_COMMENT_LIKE_OR_UNLIKE);
        consumer.setNamesrvAddr(namesrvAddr);
        consumer.subscribe(MQConstants.TOPIC_COMMENT_LIKE_OR_UNLIKE, "*");
        consumer.setConsumeFromWhere(ConsumeFromWhere.CONSUME_FROM_LAST_OFFSET);
        consumer.setMessageModel(MessageModel.CLUSTERING);
        consumer.setMaxReconsumeTimes(3);
        consumer.setConsumeMessageBatchMaxSize(30);
        consumer.registerMessageListener((MessageListenerOrderly) (messages, context) -> {
            try {
                rateLimiter.acquire();
                // LinkedHashMap 后写覆盖前写：同一批内只保留“用户 + 评论”的最后一次操作。
                Map<String, LikeUnlikeCommentMqDTO> latest = new LinkedHashMap<>();
                messages.forEach(message -> {
                    LikeUnlikeCommentMqDTO dto = JsonUtils.parseObject(
                            new String(message.getBody(), StandardCharsets.UTF_8), LikeUnlikeCommentMqDTO.class);
                    if (dto != null && dto.getUserId() != null && dto.getCommentId() != null) {
                        latest.put(dto.getUserId() + ":" + dto.getCommentId(), dto);
                    }
                });
                persist(new ArrayList<>(latest.values()));
                return ConsumeOrderlyStatus.SUCCESS;
            } catch (Exception ex) {
                log.error("评论点赞批量写库失败", ex);
                return ConsumeOrderlyStatus.SUSPEND_CURRENT_QUEUE_A_MOMENT;
            }
        });
        consumer.start();
        return consumer;
    }

    /**
     * 实际状态变化判断
     * @param operations
     */
    private void persist(List<LikeUnlikeCommentMqDTO> operations) {
        if (operations.isEmpty()) return;
        List<CommentLikeDO> requested = operations.stream().map(dto -> CommentLikeDO.builder()
                .id(dto.getId()).userId(dto.getUserId()).commentId(dto.getCommentId())
                .createTime(dto.getCreateTime() == null ? LocalDateTime.now() : dto.getCreateTime()).build()).toList();
        List<CommentLikeDO> existing = commentLikeDOMapper.selectByPairs(requested);
        Set<String> existingKeys = existing.stream().map(this::pairKey).collect(Collectors.toSet());

        List<CommentLikeDO> likes = operations.stream().filter(dto -> Objects.equals(dto.getType(), 1))
                .map(dto -> requested.stream().filter(row -> Objects.equals(row.getUserId(), dto.getUserId())
                        && Objects.equals(row.getCommentId(), dto.getCommentId())).findFirst().orElseThrow())
                .filter(row -> !existingKeys.contains(pairKey(row))).toList();
        List<LikeUnlikeCommentMqDTO> unlikes = operations.stream().filter(dto -> Objects.equals(dto.getType(), 0))
                .filter(dto -> existingKeys.contains(dto.getUserId() + ":" + dto.getCommentId())).toList();

        transactionTemplate.executeWithoutResult(status -> {
            if (!likes.isEmpty()) commentLikeDOMapper.batchInsert(likes);
            for (LikeUnlikeCommentMqDTO unlike : unlikes) {
                commentLikeDOMapper.deleteByUserIdAndCommentId(unlike.getUserId(), unlike.getCommentId());
            }
        });

    }

    private String pairKey(CommentLikeDO row) { return row.getUserId() + ":" + row.getCommentId(); }

    @PreDestroy
    public void destroy() {
        if (consumer != null) consumer.shutdown();
    }
}
