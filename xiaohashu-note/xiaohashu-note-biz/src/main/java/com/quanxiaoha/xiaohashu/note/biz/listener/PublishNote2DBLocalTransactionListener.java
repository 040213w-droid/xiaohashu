package com.quanxiaoha.xiaohashu.note.biz.listener;

import com.quanxiaoha.framework.common.util.JsonUtils;
import com.quanxiaoha.xiaohashu.note.biz.constant.MQConstants;
import com.quanxiaoha.xiaohashu.note.biz.constant.RedisKeyConstants;
import com.quanxiaoha.xiaohashu.note.biz.domain.dataobject.NoteDO;
import com.quanxiaoha.xiaohashu.note.biz.domain.mapper.NoteDOMapper;
import com.quanxiaoha.xiaohashu.note.biz.enums.NoteOperateEnum;
import com.quanxiaoha.xiaohashu.note.biz.model.dto.NoteOperateMqDTO;
import com.quanxiaoha.xiaohashu.note.biz.model.dto.PublishNoteDTO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQTransactionListener;
import org.apache.rocketmq.spring.core.RocketMQLocalTransactionListener;
import org.apache.rocketmq.spring.core.RocketMQLocalTransactionState;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.charset.StandardCharsets;

/**
 * 发布笔记事务监听器：MySQL 写入成功后才提交消息，让 KV 服务保存 Cassandra 正文。
 */
@RocketMQTransactionListener
@Slf4j
public class PublishNote2DBLocalTransactionListener implements RocketMQLocalTransactionListener {

    @Resource
    private NoteDOMapper noteDOMapper;
    @Resource
    private RedisTemplate<String, String> redisTemplate;
    @Resource
    private RocketMQTemplate rocketMQTemplate;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RocketMQLocalTransactionState executeLocalTransaction(Message msg, Object arg) {
        PublishNoteDTO dto = null;
        try {
            dto = parsePayload(msg);
            noteDOMapper.insert(toNoteDO(dto));

            PublishNoteDTO committedNote = dto;
            // MySQL 真正提交后再删缓存、发送计数消息，防止消费者先于数据库提交读取到旧数据。
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    try {
                        redisTemplate.delete(RedisKeyConstants.buildPublishedNoteListKey(committedNote.getCreatorId()));
                        sendNoteCountMessage(committedNote);
                        sendDelayDeleteMessage(committedNote.getCreatorId());
                    } catch (Exception e) {
                        // 本地事务已经提交，后置消息失败只记录日志，不能把已落库的笔记误判为回滚。
                        log.error("==> 发布笔记提交后的缓存或计数消息发送失败, noteId: {}", committedNote.getId(), e);
                    }
                }
            });
            return RocketMQLocalTransactionState.COMMIT;
        } catch (Exception e) {
            // 方法捕获了异常，需要手动标记 Spring 事务回滚。
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            log.error("==> 发布笔记本地事务失败, noteId: {}", dto == null ? null : dto.getId(), e);
            return RocketMQLocalTransactionState.ROLLBACK;
        }
    }

    @Override
    public RocketMQLocalTransactionState checkLocalTransaction(Message msg) {
        PublishNoteDTO dto = parsePayload(msg);
        // Broker 回查时，以 MySQL 中是否已有该笔记作为本地事务最终状态。
        return noteDOMapper.selectCountByNoteId(dto.getId()) > 0
                ? RocketMQLocalTransactionState.COMMIT : RocketMQLocalTransactionState.ROLLBACK;
    }

    private PublishNoteDTO parsePayload(Message msg) {
        Object payload = msg.getPayload();
        String json = payload instanceof byte[] bytes
                ? new String(bytes, StandardCharsets.UTF_8) : String.valueOf(payload);
        return JsonUtils.parseObject(json, PublishNoteDTO.class);
    }

    private NoteDO toNoteDO(PublishNoteDTO dto) {
        return NoteDO.builder().id(dto.getId()).title(dto.getTitle())
                .isContentEmpty(dto.getIsContentEmpty()).creatorId(dto.getCreatorId())
                .topicId(dto.getTopicId()).topicName(dto.getTopicName()).isTop(dto.getIsTop())
                .type(dto.getType()).imgUris(dto.getImgUris()).videoUri(dto.getVideoUri())
                .visible(dto.getVisible()).createTime(dto.getCreateTime()).updateTime(dto.getUpdateTime())
                .status(dto.getStatus()).contentUuid(dto.getContentUuid()).build();
    }

    private void sendNoteCountMessage(PublishNoteDTO dto) {
        NoteOperateMqDTO countMessage = NoteOperateMqDTO.builder().creatorId(dto.getCreatorId())
                .noteId(dto.getId()).type(NoteOperateEnum.PUBLISH.getCode()).build();
        rocketMQTemplate.syncSend(MQConstants.TOPIC_NOTE_OPERATE + ":" + MQConstants.TAG_NOTE_PUBLISH,
                MessageBuilder.withPayload(JsonUtils.toJsonString(countMessage)).build());
    }

    private void sendDelayDeleteMessage(Long creatorId) {
        rocketMQTemplate.syncSend(MQConstants.TOPIC_DELAY_DELETE_PUBLISHED_NOTE_LIST_CACHE,
                MessageBuilder.withPayload(String.valueOf(creatorId)).build(), 3000, 1);
    }
}
