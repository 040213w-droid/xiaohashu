package com.quanxiaoha.xiaohashu.kv.biz.consumer;

import com.quanxiaoha.framework.common.util.JsonUtils;
import com.quanxiaoha.xiaohashu.kv.biz.constant.MQConstants;
import com.quanxiaoha.xiaohashu.kv.biz.model.dto.PublishNoteDTO;
import com.quanxiaoha.xiaohashu.kv.biz.service.NoteContentService;
import com.quanxiaoha.xiaohashu.kv.dto.req.AddNoteContentReqDTO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;

/** MySQL 本地事务提交后，将笔记正文保存到 Cassandra。 */
@Component
@Slf4j
@RocketMQMessageListener(
        consumerGroup = "xiaohashu_group_" + MQConstants.TOPIC_PUBLISH_NOTE_TRANSACTION,
        topic = MQConstants.TOPIC_PUBLISH_NOTE_TRANSACTION)
public class PublishNoteConsumer implements RocketMQListener<String> {
    @Resource
    private NoteContentService noteContentService;

    @Override
    public void onMessage(String body) {
        PublishNoteDTO dto = JsonUtils.parseObject(body, PublishNoteDTO.class);
        // 消费失败时让异常向外抛出，RocketMQ 会按策略重试，保证正文最终写入。
        noteContentService.addNoteContent(AddNoteContentReqDTO.builder()
                .uuid(dto.getContentUuid()).content(dto.getContent()).build());
        log.info("==> 事务消息正文已保存到 Cassandra, uuid: {}", dto.getContentUuid());
    }
}
