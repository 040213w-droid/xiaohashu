package com.quanxiaoha.xiaohashu.count.biz.consumer;

import com.quanxiaoha.framework.common.util.JsonUtils;
import com.quanxiaoha.xiaohashu.count.biz.constant.MQConstants;
import com.quanxiaoha.xiaohashu.count.biz.constant.RedisKeyConstants;
import com.quanxiaoha.xiaohashu.count.biz.domain.mapper.UserCountDOMapper;
import com.quanxiaoha.xiaohashu.count.biz.model.dto.NoteOperateMqDTO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.common.message.Message;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * 用户发布笔记数消费者。发布执行 +1，删除执行 -1。
 */
@Component
@Slf4j
@RocketMQMessageListener(
        consumerGroup = "xiaohashu_group_" + MQConstants.TOPIC_NOTE_OPERATE,
        topic = MQConstants.TOPIC_NOTE_OPERATE
)
public class CountNotePublishConsumer implements RocketMQListener<Message> {

    @Resource
    private RedisTemplate<String, Object> redisTemplate;
    @Resource
    private UserCountDOMapper userCountDOMapper;

    @Override
    public void onMessage(Message message) {
        String bodyJson = new String(message.getBody(), StandardCharsets.UTF_8);
        String tag = message.getTags();

        if (Objects.equals(tag, MQConstants.TAG_NOTE_PUBLISH)) {
            handleTagMessage(bodyJson, 1L);
        } else if (Objects.equals(tag, MQConstants.TAG_NOTE_DELETE)) {
            handleTagMessage(bodyJson, -1L);
        } else {
            log.warn("==> 忽略未知笔记操作 Tag: {}", tag);
        }
    }

    private void handleTagMessage(String bodyJson, long count) {
        NoteOperateMqDTO mqDTO = JsonUtils.parseObject(bodyJson, NoteOperateMqDTO.class);
        if (Objects.isNull(mqDTO) || Objects.isNull(mqDTO.getCreatorId())) {
            return;
        }

        String redisKey = RedisKeyConstants.buildCountUserKey(mqDTO.getCreatorId());
        if (redisTemplate.hasKey(redisKey)) {
            redisTemplate.opsForHash().increment(
                    redisKey, RedisKeyConstants.FIELD_NOTE_TOTAL, count);
        }

        userCountDOMapper.insertOrUpdateNoteTotalByUserId(count, mqDTO.getCreatorId());
    }
}
