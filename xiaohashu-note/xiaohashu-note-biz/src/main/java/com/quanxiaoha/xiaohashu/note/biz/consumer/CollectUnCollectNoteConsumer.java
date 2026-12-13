package com.quanxiaoha.xiaohashu.note.biz.consumer;

import com.google.common.util.concurrent.RateLimiter;
import com.quanxiaoha.framework.common.util.JsonUtils;
import com.quanxiaoha.xiaohashu.note.biz.constant.MQConstants;
import com.quanxiaoha.xiaohashu.note.biz.domain.dataobject.NoteCollectionDO;
import com.quanxiaoha.xiaohashu.note.biz.domain.dataobject.NoteDO;
import com.quanxiaoha.xiaohashu.note.biz.domain.mapper.NoteCollectionDOMapper;
import com.quanxiaoha.xiaohashu.note.biz.domain.mapper.NoteDOMapper;
import com.quanxiaoha.xiaohashu.note.biz.enums.CollectUnCollectNoteTypeEnum;
import com.quanxiaoha.xiaohashu.note.biz.model.dto.CollectUnCollectNoteMqDTO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.common.message.Message;
import org.apache.rocketmq.spring.annotation.ConsumeMode;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * 收藏、取消收藏顺序消息消费者。
 */
@Component
@Slf4j
@RocketMQMessageListener(
        consumerGroup = "xiaohashu_group_" + MQConstants.TOPIC_COLLECT_OR_UN_COLLECT,
        topic = MQConstants.TOPIC_COLLECT_OR_UN_COLLECT,
        consumeMode = ConsumeMode.ORDERLY
)
public class CollectUnCollectNoteConsumer implements RocketMQListener<Message> {

    /** 每秒最多处理 5000 条关系落库消息。 */
    private static final RateLimiter RATE_LIMITER = RateLimiter.create(5000);

    @Resource
    private NoteCollectionDOMapper noteCollectionDOMapper;
    @Resource
    private NoteDOMapper noteDOMapper;
    @Resource
    private RocketMQTemplate rocketMQTemplate;

    @Override
    public void onMessage(Message message) {
        RATE_LIMITER.acquire();
        String bodyJson = new String(message.getBody(), StandardCharsets.UTF_8);
        String tag = message.getTags();

        if (Objects.equals(tag, MQConstants.TAG_COLLECT)) {
            persist(bodyJson, CollectUnCollectNoteTypeEnum.COLLECT);
        } else if (Objects.equals(tag, MQConstants.TAG_UN_COLLECT)) {
            persist(bodyJson, CollectUnCollectNoteTypeEnum.UN_COLLECT);
        } else {
            log.warn("==> 忽略未知收藏消息 Tag: {}", tag);
        }
    }

    private void persist(String bodyJson, CollectUnCollectNoteTypeEnum operationType) {
        CollectUnCollectNoteMqDTO mqDTO = JsonUtils.parseObject(bodyJson, CollectUnCollectNoteMqDTO.class);
        if (Objects.isNull(mqDTO)) {
            return;
        }

        // 先判断当前数据库状态，保证 MQ 重投不会产生重复计数。
        boolean isCollected = noteCollectionDOMapper.selectCountByUserIdAndNoteId(
                mqDTO.getUserId(), mqDTO.getNoteId()) > 0;
        if ((Objects.equals(operationType, CollectUnCollectNoteTypeEnum.COLLECT) && isCollected)
                || (Objects.equals(operationType, CollectUnCollectNoteTypeEnum.UN_COLLECT) && !isCollected)) {
            log.info("==> 收藏状态未变化，忽略重复消息, userId: {}, noteId: {}, operation: {}",
                    mqDTO.getUserId(), mqDTO.getNoteId(), operationType);
            return;
        }

        NoteCollectionDO collectionDO = NoteCollectionDO.builder()
                .userId(mqDTO.getUserId())
                .noteId(mqDTO.getNoteId())
                .createTime(mqDTO.getCreateTime())
                .status(operationType.getCode())
                .build();
        noteCollectionDOMapper.insertOrUpdate(collectionDO);

        NoteDO noteDO = noteDOMapper.selectByPrimaryKey(mqDTO.getNoteId());
        if (Objects.nonNull(noteDO)) {
            mqDTO.setCreatorId(noteDO.getCreatorId());
        }

        org.springframework.messaging.Message<String> countMessage = MessageBuilder
                .withPayload(JsonUtils.toJsonString(mqDTO)).build();
        rocketMQTemplate.asyncSend(MQConstants.TOPIC_COUNT_NOTE_COLLECT, countMessage, new SendCallback() {
            @Override
            public void onSuccess(SendResult sendResult) {
                log.info("==> 【计数: 笔记收藏】MQ 发送成功，SendResult: {}", sendResult);
            }

            @Override
            public void onException(Throwable throwable) {
                log.error("==> 【计数: 笔记收藏】MQ 发送异常", throwable);
            }
        });
    }
}
