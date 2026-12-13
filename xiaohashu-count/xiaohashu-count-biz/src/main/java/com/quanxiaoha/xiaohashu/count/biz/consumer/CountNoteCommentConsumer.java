package com.quanxiaoha.xiaohashu.count.biz.consumer;

import com.github.phantomthief.collection.BufferTrigger;
import com.google.common.collect.Lists;
import com.quanxiaoha.framework.common.util.JsonUtils;
import com.quanxiaoha.xiaohashu.count.biz.constant.MQConstants;
import com.quanxiaoha.xiaohashu.count.biz.constant.RedisKeyConstants;
import com.quanxiaoha.xiaohashu.count.biz.domain.mapper.NoteCountDOMapper;
import com.quanxiaoha.xiaohashu.count.biz.model.dto.CountPublishCommentMqDTO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;
import org.springframework.data.redis.core.RedisTemplate;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** 聚合评论消息，批量更新笔记评论总数。 */
@Component
@Slf4j
@RocketMQMessageListener(consumerGroup = "xiaohashu_group_" + MQConstants.TOPIC_COUNT_NOTE_COMMENT,
        topic = MQConstants.TOPIC_COUNT_NOTE_COMMENT)
public class CountNoteCommentConsumer implements RocketMQListener<String> {
    @Resource
    private NoteCountDOMapper noteCountDOMapper;
    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    private final BufferTrigger<String> bufferTrigger = BufferTrigger.<String>batchBlocking()
            .bufferSize(50000)
            .batchSize(1000)
            .linger(Duration.ofSeconds(1))
            .setConsumerEx(this::consumeBatch)
            .build();

    @Override
    public void onMessage(String body) {
        bufferTrigger.enqueue(body);
    }

    private void consumeBatch(List<String> bodies) {
        List<CountPublishCommentMqDTO> comments = Lists.newArrayList();
        for (String body : bodies) {
            try {
                comments.addAll(JsonUtils.parseList(body, CountPublishCommentMqDTO.class));
            } catch (Exception ex) {
                log.error("解析评论计数消息失败: {}", body, ex);
            }
        }

        //noteId 分组，并把同一笔记的评论增量合并
        Map<Long, Integer> noteCounts = comments.stream()
                .filter(item -> item.getNoteId() != null)
                .collect(Collectors.groupingBy(CountPublishCommentMqDTO::getNoteId,
                        Collectors.summingInt(item -> item.getDelta() == null ? 1 : item.getDelta())));
        noteCounts.forEach((noteId, count) ->
        {
            noteCountDOMapper.insertOrUpdateCommentTotalByNoteId(count, noteId);
            String key = RedisKeyConstants.buildCountNoteKey(noteId);
            //Redis 只有在计数 Hash 已经存在时才更新
            if (Boolean.TRUE.equals(redisTemplate.hasKey(key))) {
                redisTemplate.opsForHash().increment(key, RedisKeyConstants.FIELD_COMMENT_TOTAL, count);
            }
        });
    }
}
