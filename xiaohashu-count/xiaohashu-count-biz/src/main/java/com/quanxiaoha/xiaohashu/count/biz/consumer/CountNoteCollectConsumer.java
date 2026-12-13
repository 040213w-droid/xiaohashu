package com.quanxiaoha.xiaohashu.count.biz.consumer;

import com.github.phantomthief.collection.BufferTrigger;
import com.google.common.collect.Maps;
import com.quanxiaoha.framework.common.util.JsonUtils;
import com.quanxiaoha.xiaohashu.count.biz.constant.MQConstants;
import com.quanxiaoha.xiaohashu.count.biz.constant.RedisKeyConstants;
import com.quanxiaoha.xiaohashu.count.biz.enums.CollectUnCollectNoteTypeEnum;
import com.quanxiaoha.xiaohashu.count.biz.model.dto.CountCollectUnCollectNoteMqDTO;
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

/**
 * 聚合笔记收藏、取消收藏消息，同时维护笔记维度和作者维度计数。
 */
@Component
@Slf4j
@RocketMQMessageListener(
        consumerGroup = "xiaohashu_group_" + MQConstants.TOPIC_COUNT_NOTE_COLLECT,
        topic = MQConstants.TOPIC_COUNT_NOTE_COLLECT
)
public class CountNoteCollectConsumer implements RocketMQListener<String> {

    @Resource
    private RedisTemplate<String, Object> redisTemplate;
    @Resource
    private RocketMQTemplate rocketMQTemplate;

    private final BufferTrigger<String> bufferTrigger = BufferTrigger.<String>batchBlocking()
            .bufferSize(50000)
            .batchSize(1000)
            .linger(Duration.ofSeconds(1))
            .setConsumerEx(this::consumeMessage)
            .build();

    @Override
    public void onMessage(String body) {
        bufferTrigger.enqueue(body);
    }

    private void consumeMessage(List<String> bodies) {
        Map<Long, Integer> noteCountMap = Maps.newHashMap();
        Map<Long, Integer> userCountMap = Maps.newHashMap();

        for (String body : bodies) {
            CountCollectUnCollectNoteMqDTO dto = JsonUtils.parseObject(
                    body, CountCollectUnCollectNoteMqDTO.class);
            if (Objects.isNull(dto)) {
                continue;
            }

            CollectUnCollectNoteTypeEnum operationType =
                    CollectUnCollectNoteTypeEnum.valueOf(dto.getType());
            if (Objects.isNull(operationType)) {
                continue;
            }

            int delta = Objects.equals(operationType, CollectUnCollectNoteTypeEnum.COLLECT) ? 1 : -1;
            if (Objects.nonNull(dto.getNoteId())) {
                noteCountMap.merge(dto.getNoteId(), delta, Integer::sum);
            }
            if (Objects.nonNull(dto.getCreatorId())) {
                userCountMap.merge(dto.getCreatorId(), delta, Integer::sum);
            }
        }

        // 只有计数缓存已经初始化时才增量更新；缓存回源由查询接口负责。
        noteCountMap.forEach((noteId, count) -> {
            String redisKey = RedisKeyConstants.buildCountNoteKey(noteId);
            if (redisTemplate.hasKey(redisKey)) {
                redisTemplate.opsForHash().increment(
                        redisKey, RedisKeyConstants.FIELD_COLLECT_TOTAL, count);
            }
        });
        userCountMap.forEach((creatorId, count) -> {
            String redisKey = RedisKeyConstants.buildCountUserKey(creatorId);
            if (redisTemplate.hasKey(redisKey)) {
                redisTemplate.opsForHash().increment(
                        redisKey, RedisKeyConstants.FIELD_COLLECT_TOTAL, count);
            }
        });

        sendCountMap(MQConstants.TOPIC_COUNT_NOTE_COLLECT_2_DB, noteCountMap, "笔记收藏数");
        sendCountMap(MQConstants.TOPIC_COUNT_USER_COLLECT_2_DB, userCountMap, "用户获得收藏数");
    }

    /** 发送聚合后的计数 Map 到削峰落库 Topic。 */
    private void sendCountMap(String topic, Map<Long, Integer> countMap, String description) {
        if (countMap.isEmpty()) {
            return;
        }
        Message<String> message = MessageBuilder
                .withPayload(JsonUtils.toJsonString(countMap)).build();
        rocketMQTemplate.asyncSend(topic, message, new SendCallback() {
            @Override
            public void onSuccess(SendResult sendResult) {
                log.info("==> 【{}入库】MQ 发送成功，SendResult: {}", description, sendResult);
            }

            @Override
            public void onException(Throwable throwable) {
                log.error("==> 【{}入库】MQ 发送异常", description, throwable);
            }
        });
    }
}
