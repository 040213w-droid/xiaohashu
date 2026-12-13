package com.quanxiaoha.xiaohashu.count.biz.consumer;

import com.github.phantomthief.collection.BufferTrigger;
import com.google.common.collect.Lists;
import com.quanxiaoha.framework.common.util.JsonUtils;
import com.quanxiaoha.xiaohashu.count.biz.constant.MQConstants;
import com.quanxiaoha.xiaohashu.count.biz.constant.RedisKeyConstants;
import com.quanxiaoha.xiaohashu.count.biz.enums.LikeUnlikeCommentTypeEnum;
import com.quanxiaoha.xiaohashu.count.biz.model.dto.AggregationCountLikeUnlikeCommentMqDTO;
import com.quanxiaoha.xiaohashu.count.biz.model.dto.CountLikeUnlikeCommentMqDTO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 计数服务：聚合评论点赞净增量，先更新 Redis，再发送第二级 MQ 批量写库。
 */
@Component
@Slf4j
@RocketMQMessageListener(
        consumerGroup = "xiaohashu_group_count_" + MQConstants.TOPIC_COMMENT_LIKE_OR_UNLIKE,
        topic = MQConstants.TOPIC_COMMENT_LIKE_OR_UNLIKE)
public class CountCommentLikeConsumer implements RocketMQListener<String> {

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
        bufferTrigger.enqueue(body);
    }

    private void consumeMessage(List<String> bodies) {
        log.info("==> 【评论点赞数更新】聚合消息, size: {}", bodies.size());
        List<CountLikeUnlikeCommentMqDTO> operations = bodies.stream()
                .map(body -> JsonUtils.parseObject(body, CountLikeUnlikeCommentMqDTO.class))
                .filter(Objects::nonNull)
                .toList();
        Map<Long, List<CountLikeUnlikeCommentMqDTO>> groupMap = operations.stream()
                .collect(Collectors.groupingBy(CountLikeUnlikeCommentMqDTO::getCommentId));
        List<AggregationCountLikeUnlikeCommentMqDTO> countList = Lists.newArrayList();
        groupMap.forEach((commentId, list) -> {
            int finalCount = 0;
            for (CountLikeUnlikeCommentMqDTO operation : list) {
                LikeUnlikeCommentTypeEnum type = LikeUnlikeCommentTypeEnum.valueOf(operation.getType());
                if (type == null) {
                    continue;
                }
                finalCount += type == LikeUnlikeCommentTypeEnum.LIKE ? 1 : -1;
            }
            countList.add(AggregationCountLikeUnlikeCommentMqDTO.builder()
                    .commentId(commentId).count(finalCount).build());
        });
        if (countList.isEmpty()) {
            return;
        }

        // 只更新已经存在的缓存，冷评论仍由数据库值在查询回源时初始化。
        countList.forEach(item -> {
            String key = RedisKeyConstants.buildCountCommentKey(item.getCommentId());
            if (Boolean.TRUE.equals(redisTemplate.hasKey(key))) {
                redisTemplate.opsForHash().increment(key, RedisKeyConstants.FIELD_LIKE_TOTAL, item.getCount());
            }
        });

        Message<String> message = MessageBuilder.withPayload(JsonUtils.toJsonString(countList)).build();
        rocketMQTemplate.asyncSend(MQConstants.TOPIC_COUNT_COMMENT_LIKE_2_DB, message, new SendCallback() {
            @Override
            public void onSuccess(SendResult sendResult) {
                log.info("==> 【计数服务：评论点赞数写库】MQ 发送成功，SendResult: {}", sendResult);
            }

            @Override
            public void onException(Throwable throwable) {
                log.error("==> 【计数服务：评论点赞数写库】MQ 发送异常", throwable);
            }
        });
    }
}
