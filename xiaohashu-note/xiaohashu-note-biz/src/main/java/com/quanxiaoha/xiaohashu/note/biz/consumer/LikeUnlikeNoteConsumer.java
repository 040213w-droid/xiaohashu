package com.quanxiaoha.xiaohashu.note.biz.consumer;

import cn.hutool.core.collection.CollUtil;
import com.google.common.collect.Lists;
import com.google.common.util.concurrent.RateLimiter;
import com.quanxiaoha.framework.common.util.JsonUtils;
import com.quanxiaoha.xiaohashu.note.biz.constant.MQConstants;
import com.quanxiaoha.xiaohashu.note.biz.domain.dataobject.NoteLikeDO;
import com.quanxiaoha.xiaohashu.note.biz.domain.mapper.NoteLikeDOMapper;
import com.quanxiaoha.xiaohashu.note.biz.model.dto.LikeUnlikeNoteMqDTO;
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
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * @author: 犬小哈
 * @date: 2024/8/9 11:52
 * @version: v1.0.0
 * @description: 笔记点赞、取消点赞 MQ 消费者
 **/
@Component
@Slf4j
public class LikeUnlikeNoteConsumer {
    @Value("${rocketmq.name-server}")
    private String namesrvAddr;

    @Resource
    private NoteLikeDOMapper noteLikeDOMapper;

    private DefaultMQPushConsumer consumer;
    private final RateLimiter rateLimiter = RateLimiter.create(5000);

    @Bean(name = "LikeUnlikeNoteConsumer")
    public DefaultMQPushConsumer mqPushConsumer() throws MQClientException {
        // 与计数消费者使用不同消费组，使关系落库和计数可以并行消费同一主题。
        String group = "xiaohashu_group1_" + MQConstants.TOPIC_LIKE_OR_UNLIKE;
        consumer = new DefaultMQPushConsumer(group);
        consumer.setNamesrvAddr(namesrvAddr);
        consumer.subscribe(MQConstants.TOPIC_LIKE_OR_UNLIKE, "*");
        consumer.setConsumeFromWhere(ConsumeFromWhere.CONSUME_FROM_LAST_OFFSET);
        consumer.setMessageModel(MessageModel.CLUSTERING);
        consumer.setMaxReconsumeTimes(3);
        consumer.setConsumeMessageBatchMaxSize(30);
        consumer.setPullInterval(1000);

        consumer.registerMessageListener((MessageListenerOrderly) (msgs, context) -> {
            log.info("==> 【笔记点赞、取消点赞】本批次消息大小: {}", msgs.size());
            try {
                // 令牌桶流控，以控制数据库能够承受的 QPS
                rateLimiter.acquire();

                // 幂等性：通过用户 ID + 笔记 ID 联合唯一索引保证

                // 消息体 JSON 字符串转 DTO
                List<LikeUnlikeNoteMqDTO> likeUnlikeNoteMqDTOS = Lists.newArrayList();
                msgs.forEach(msg -> {
                    String msgJson = new String(msg.getBody());
                    log.info("==> Consumer - Received message: {}", msgJson);
                    likeUnlikeNoteMqDTOS.add(JsonUtils.parseObject(msgJson, LikeUnlikeNoteMqDTO.class));
                });

                // 1. 内存级操作合并：先按用户 ID 分组
                Map<Long, List<LikeUnlikeNoteMqDTO>> groupMap = likeUnlikeNoteMqDTOS.stream()
                        .collect(Collectors.groupingBy(LikeUnlikeNoteMqDTO::getUserId));

                // 对每个用户的操作按 noteId 二次分组；偶数次操作抵消，奇数次保留最后一次
                List<LikeUnlikeNoteMqDTO> finalOperations = groupMap.values().stream()
                        .flatMap(userOperations -> {
                            Map<Long, List<LikeUnlikeNoteMqDTO>> noteGroupMap = userOperations.stream()
                                    .collect(Collectors.groupingBy(LikeUnlikeNoteMqDTO::getNoteId));
                            return noteGroupMap.entrySet().stream()
                                    .filter(entry -> entry.getValue().size() % 2 != 0)
                                    .map(entry -> {
                                        List<LikeUnlikeNoteMqDTO> operations = entry.getValue();
                                        return operations.get(operations.size() - 1);
                                    });
                        })
                        .toList();

                // 2. 批量写入数据库
                if (CollUtil.isNotEmpty(finalOperations)) {
                    List<NoteLikeDO> noteLikeDOS = finalOperations.stream()
                            .map(finalOperation -> NoteLikeDO.builder()
                                    .userId(finalOperation.getUserId())
                                    .noteId(finalOperation.getNoteId())
                                    .createTime(finalOperation.getCreateTime())
                                    .status(finalOperation.getType())
                                    .build())
                            .toList();
                    noteLikeDOMapper.batchInsertOrUpdate(noteLikeDOS);
                }
                return ConsumeOrderlyStatus.SUCCESS;
            } catch (Exception ex) {
                log.error("笔记点赞批量写库失败", ex);
                return ConsumeOrderlyStatus.SUSPEND_CURRENT_QUEUE_A_MOMENT;
            }
        });
        consumer.start();
        return consumer;
    }

    @PreDestroy
    public void destroy() {
        if (consumer != null) {
            consumer.shutdown();
        }
    }
}
