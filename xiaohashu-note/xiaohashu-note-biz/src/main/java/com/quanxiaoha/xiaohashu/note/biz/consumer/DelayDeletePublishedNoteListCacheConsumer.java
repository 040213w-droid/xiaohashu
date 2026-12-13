package com.quanxiaoha.xiaohashu.note.biz.consumer;

import com.quanxiaoha.xiaohashu.note.biz.constant.MQConstants;
import com.quanxiaoha.xiaohashu.note.biz.constant.RedisKeyConstants;
import jakarta.annotation.Resource;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

/** 延迟再次删除发布列表缓存，用于缩小并发读写产生脏缓存的窗口。 */
@Component
@RocketMQMessageListener(
        consumerGroup = "xiaohashu_group_" + MQConstants.TOPIC_DELAY_DELETE_PUBLISHED_NOTE_LIST_CACHE,
        topic = MQConstants.TOPIC_DELAY_DELETE_PUBLISHED_NOTE_LIST_CACHE)
public class DelayDeletePublishedNoteListCacheConsumer implements RocketMQListener<String> {
    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    @Override
    public void onMessage(String userId) {
        redisTemplate.delete(RedisKeyConstants.buildPublishedNoteListKey(Long.valueOf(userId)));
    }
}
