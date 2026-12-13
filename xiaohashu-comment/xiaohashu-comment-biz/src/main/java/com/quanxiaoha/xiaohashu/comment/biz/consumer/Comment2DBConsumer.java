package com.quanxiaoha.xiaohashu.comment.biz.consumer;

import cn.hutool.core.collection.CollUtil;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.google.common.util.concurrent.RateLimiter;
import com.quanxiaoha.framework.common.util.JsonUtils;
import com.quanxiaoha.xiaohashu.comment.biz.constant.MQConstants;
import com.quanxiaoha.xiaohashu.comment.biz.constant.RedisKeyConstants;
import com.quanxiaoha.xiaohashu.comment.biz.domain.dataobject.CommentDO;
import com.quanxiaoha.xiaohashu.comment.biz.domain.mapper.CommentDOMapper;
import com.quanxiaoha.xiaohashu.comment.biz.enums.CommentLevelEnum;
import com.quanxiaoha.xiaohashu.comment.biz.model.bo.CommentBO;
import com.quanxiaoha.xiaohashu.comment.biz.model.dto.CountPublishCommentMqDTO;
import com.quanxiaoha.xiaohashu.comment.biz.model.dto.PublishCommentMqDTO;
import com.quanxiaoha.xiaohashu.comment.biz.rpc.KeyValueRpcService;
import jakarta.annotation.PreDestroy;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerConcurrently;
import org.apache.rocketmq.client.exception.MQClientException;
import org.apache.rocketmq.common.consumer.ConsumeFromWhere;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.common.protocol.heartbeat.MessageModel;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.scripting.support.ResourceScriptSource;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

/**
 * @author: 犬小哈
 * @date: 2024/8/9 11:52
 * @version: v1.0.0
 * @description: 评论批量写库
 **/

@Component
@Slf4j
public class Comment2DBConsumer {
    @Value("${rocketmq.name-server}")
    private String namesrvAddr;

    @Resource
    private CommentDOMapper commentDOMapper;
    @Resource
    private TransactionTemplate transactionTemplate;
    @Resource
    private KeyValueRpcService keyValueRpcService;
    @Resource
    private RocketMQTemplate rocketMQTemplate;
    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    private DefaultMQPushConsumer consumer;
    // 每秒创建 1000 个令牌
    private final RateLimiter rateLimiter = RateLimiter.create(1000);

    @Bean
    public DefaultMQPushConsumer mqPushConsumer() throws MQClientException {
        String group = "xiaohashu_group_" + MQConstants.TOPIC_PUBLISH_COMMENT;
        consumer = new DefaultMQPushConsumer(group);
        consumer.setNamesrvAddr(namesrvAddr);
        consumer.subscribe(MQConstants.TOPIC_PUBLISH_COMMENT, "*");
        consumer.setConsumeFromWhere(ConsumeFromWhere.CONSUME_FROM_LAST_OFFSET);
        consumer.setMessageModel(MessageModel.CLUSTERING);
        consumer.setConsumeMessageBatchMaxSize(30);

        consumer.registerMessageListener((MessageListenerConcurrently) (msgs, context) -> {
            log.info("==> 本批次消息大小: {}", msgs.size());
            try {
                rateLimiter.acquire();
                List<PublishCommentMqDTO> messageDTOs = Lists.newArrayList();
                for (MessageExt msg : msgs) {
                    String json = new String(msg.getBody(), StandardCharsets.UTF_8);
                    log.info("==> Consumer - Received message: {}", json);

                    PublishCommentMqDTO dto = JsonUtils.parseObject(json, PublishCommentMqDTO.class);
                    if (dto == null || dto.getCommentId() == null) {
                        // 缺少业务主键的消息无法安全重试，记录后只丢弃当前坏消息。
                        log.error("评论消息缺少 commentId，跳过: {}", json);
                        continue;
                    }
                    messageDTOs.add(dto);
                }
                if (messageDTOs.isEmpty()) return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;

                // MQ 可能重复投递：先过滤已经落库的业务主键，避免评论计数和 KV 正文被重复处理。
                List<CommentDO> existingRows = commentDOMapper.selectByCommentIds(
                        messageDTOs.stream()
                        .map(PublishCommentMqDTO::getCommentId)
                        .distinct()
                        .toList());
                Set<Long> existingIds = existingRows == null ? Set.of() : existingRows
                        .stream()
                        .map(CommentDO::getId)
                        .collect(Collectors.toSet());
                messageDTOs = messageDTOs.stream().filter(dto -> !existingIds.contains(dto.getCommentId())).toList();
                if (messageDTOs.isEmpty()) return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;

                List<Long> replyIds = messageDTOs.stream()
                        .map(PublishCommentMqDTO::getReplyCommentId)
                        .filter(Objects::nonNull)
                        .toList();
                Map<Long, CommentDO> replyMap = Maps.newHashMap();
                if (CollUtil.isNotEmpty(replyIds)) {
                    List<CommentDO> replies = commentDOMapper.selectByCommentIds(replyIds);
                    if (CollUtil.isNotEmpty(replies)) {
                        replyMap = replies.stream().collect(Collectors.toMap(CommentDO::getId, item -> item));
                    }
                }

                final Map<Long, CommentDO> resolvedReplyMap = replyMap;
                List<CommentBO> comments = Lists.newArrayList();
                for (PublishCommentMqDTO dto : messageDTOs) {
                    try {
                        comments.add(toCommentBO(dto, resolvedReplyMap));
                    } catch (IllegalArgumentException ex) {
                        // 评论不存在、跨笔记回复等属于不可重试的业务错误，只丢弃当前坏消息。
                        log.error("评论消息业务校验失败，结束该消息消费: {}", ex.getMessage(), ex);
                    }
                }
                if (comments.isEmpty()) return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
                log.info("## 清洗后的 CommentBOS: {}", JsonUtils.toJsonString(comments));

                // 编程式事务，保证整体操作的原子性
                transactionTemplate.execute(status -> {
                    try {
                        // 先批量存入评论元数据
                        commentDOMapper.batchInsert(comments);

                        // 过滤出评论内容不为空的 BO
                        List<CommentBO> commentContentNotEmptyBOS = comments.stream()
                                .filter(comment -> Boolean.FALSE.equals(comment.getIsContentEmpty()))
                                .toList();
                        if (CollUtil.isNotEmpty(commentContentNotEmptyBOS)) {
                            // 批量存入评论内容
                            keyValueRpcService.batchSaveCommentContent(commentContentNotEmptyBOS);
                        }

                        return true;
                    } catch (Exception ex) {
                        status.setRollbackOnly();
                        log.error("评论批量写入事务执行失败", ex);
                        throw ex;
                    }
                });

                // 数据库提交后再更新缓存；Lua 会保证热门评论 ZSet 的 500 条上限。
                syncOneLevelComment2RedisZSet(comments);

                // 只有事务成功后才发送计数消息，避免数据库回滚但计数已增加。
                List<CountPublishCommentMqDTO> countMessages = comments.stream()
                        .map(comment -> CountPublishCommentMqDTO.builder()
                                .noteId(comment.getNoteId())
                                .commentId(comment.getId())
                                .level(comment.getLevel())
                                .parentId(comment.getParentId())
                                .delta(1)
                                .build())
                        .toList();
                rocketMQTemplate.asyncSend(MQConstants.TOPIC_COUNT_NOTE_COMMENT,
                        MessageBuilder.withPayload(JsonUtils.toJsonString(countMessages)).build(),
                        new SendCallback() {
                            @Override
                            public void onSuccess(SendResult sendResult) {
                                log.debug("评论计数消息发送成功: {}", sendResult);
                            }

                            @Override
                            public void onException(Throwable throwable) {
                                log.error("评论计数消息发送失败", throwable);
                            }
                        });
                return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
            } catch (Exception ex) {
                log.error("评论批量写库失败", ex);
                return ConsumeConcurrentlyStatus.RECONSUME_LATER;
            }
        });
        consumer.start();
        return consumer;
    }

    private void syncOneLevelComment2RedisZSet(List<CommentBO> comments) {
        comments.stream()
                .filter(comment -> Objects.equals(comment.getLevel(), CommentLevelEnum.ONE.getCode()))
                .collect(Collectors.groupingBy(CommentBO::getNoteId))
                .forEach((noteId, oneLevelComments) -> {
                    DefaultRedisScript<Long> script = new DefaultRedisScript<>();
                    script.setScriptSource(new ResourceScriptSource(
                            new ClassPathResource("/lua/add_hot_comments.lua")));
                    script.setResultType(Long.class);
                    List<Object> args = new ArrayList<>();
                    oneLevelComments.forEach(comment -> {
                        args.add(comment.getId());
                        args.add(0);
                    });
                    redisTemplate.execute(script,
                            Collections.singletonList(RedisKeyConstants.buildCommentListKey(noteId)),
                            args.toArray());
                });
    }

    /**
     * MQ 中的发布数据 PublishCommentMqDTO
     *                ↓
     * 数据库落库前使用的 CommentBO
     * @param dto
     * @param replyMap
     * @return
     */
    private CommentBO toCommentBO(PublishCommentMqDTO dto, Map<Long, CommentDO> replyMap) {
        String imageUrl = dto.getImageUrl();
        CommentBO comment = CommentBO.builder()
                .id(dto.getCommentId())
                .noteId(dto.getNoteId())
                .userId(dto.getCreatorId())
                .isContentEmpty(true)
                .imageUrl(StringUtils.defaultString(imageUrl))
                .level(CommentLevelEnum.ONE.getCode())
                .parentId(dto.getNoteId())
                .replyTotal(0L)
                .likeTotal(0L)
                .replyCommentId(0L)
                .replyUserId(0L)
                .isTop(false)
                .createTime(dto.getCreateTime())
                .updateTime(dto.getCreateTime())
                .build();

        if (StringUtils.isNotBlank(dto.getContent())) {
            comment.setContentUuid(UUID.randomUUID().toString());
            comment.setContent(dto.getContent());
            comment.setIsContentEmpty(false);
        }

        Long replyId = dto.getReplyCommentId();
        if (replyId != null && replyId != 0L && !replyMap.containsKey(replyId)) {
            throw new IllegalArgumentException("回复的评论不存在: " + replyId);
        }
        CommentDO reply = replyMap.get(replyId);
        if (reply != null) {
            if (!Objects.equals(reply.getNoteId(), dto.getNoteId())) {
                throw new IllegalArgumentException("回复评论不属于当前笔记: " + replyId);
            }
            comment.setLevel(CommentLevelEnum.TWO.getCode());
            comment.setReplyCommentId(replyId);
            comment.setParentId(Objects.equals(reply.getLevel(), CommentLevelEnum.TWO.getCode())
                    ? reply.getParentId() : reply.getId());
            comment.setReplyUserId(reply.getUserId());
        }
        return comment;
    }

    @PreDestroy
    public void destroy() {
        if (consumer != null) {
            consumer.shutdown();
        }
    }
}
