package com.quanxiaoha.xiaohashu.data.align.consumer;

import com.quanxiaoha.framework.common.util.JsonUtils;
import com.quanxiaoha.xiaohashu.data.align.constant.MQConstants;
import com.quanxiaoha.xiaohashu.data.align.constant.RedisKeyConstants;
import com.quanxiaoha.xiaohashu.data.align.constant.TableConstants;
import com.quanxiaoha.xiaohashu.data.align.domain.mapper.InsertRecordMapper;
import com.quanxiaoha.xiaohashu.data.align.model.dto.CollectUnCollectNoteMqDTO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.scripting.support.ResourceScriptSource;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.Objects;

/** 消费收藏变更消息，把受影响的笔记和作者写入今日增量表。 */
@Slf4j
@Component
@ConditionalOnProperty(name = "rocketmq.consumer.enabled", havingValue = "true", matchIfMissing = true)
@RocketMQMessageListener(
        consumerGroup = "xiaohashu_group_data_align_" + MQConstants.TOPIC_COUNT_NOTE_COLLECT,
        topic = MQConstants.TOPIC_COUNT_NOTE_COLLECT)
public class TodayNoteCollectIncrementData2DBConsumer implements RocketMQListener<String> {

    private static final RedisScript<Long> BLOOM_ADD_SCRIPT = RedisScript.of(
            "return redis.call('BF.ADD', KEYS[1], ARGV[1])", Long.class);
    @Resource
    private RedisTemplate<String, Object> redisTemplate;
    @Resource
    private InsertRecordMapper insertRecordMapper;
    @Value("${table.shards:1}")
    private int tableShards;

    @Override
    public void onMessage(String body) {
        log.info("收到笔记收藏计数消息：{}", body);
        CollectUnCollectNoteMqDTO message = JsonUtils.parseObject(body, CollectUnCollectNoteMqDTO.class);
        if (message == null || message.getNoteId() == null || message.getCreatorId() == null) {
            log.warn("忽略字段不完整的收藏计数消息：{}", body);
            return;
        }
        String date = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        recordNoteChange(date, message.getNoteId());
        recordAuthorChange(date, message.getCreatorId());
    }

    private void recordNoteChange(String date, Long noteId) {
        String key = RedisKeyConstants.buildBloomNoteCollectNoteIdListKey(date);
        if (!mayExist(key, noteId)) {
            String suffix = TableConstants.buildTableNameSuffix(date, Math.floorMod(noteId, tableShards));
            insertRecordMapper.insert2DataAlignNoteCollectCountTempTable(suffix, noteId);
            redisTemplate.execute(BLOOM_ADD_SCRIPT, Collections.singletonList(key), noteId);
        }
    }

    private void recordAuthorChange(String date, Long creatorId) {
        String key = RedisKeyConstants.buildBloomNoteCollectUserIdListKey(date);
        if (!mayExist(key, creatorId)) {
            String suffix = TableConstants.buildTableNameSuffix(date, Math.floorMod(creatorId, tableShards));
            insertRecordMapper.insert2DataAlignUserCollectCountTempTable(suffix, creatorId);
            redisTemplate.execute(BLOOM_ADD_SCRIPT, Collections.singletonList(key), creatorId);
        }
    }

    private boolean mayExist(String key, Long value) {
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setScriptSource(new ResourceScriptSource(
                new ClassPathResource("lua/bloom_today_note_like_check.lua")));
        script.setResultType(Long.class);
        return Objects.equals(redisTemplate.execute(script, Collections.singletonList(key), value), 1L);
    }
}
