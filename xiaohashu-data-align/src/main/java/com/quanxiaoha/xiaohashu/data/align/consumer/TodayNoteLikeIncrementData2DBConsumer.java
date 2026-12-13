package com.quanxiaoha.xiaohashu.data.align.consumer;

import com.quanxiaoha.framework.common.util.JsonUtils;
import com.quanxiaoha.xiaohashu.data.align.constant.MQConstants;
import com.quanxiaoha.xiaohashu.data.align.constant.RedisKeyConstants;
import com.quanxiaoha.xiaohashu.data.align.constant.TableConstants;
import com.quanxiaoha.xiaohashu.data.align.domain.mapper.InsertRecordMapper;
import com.quanxiaoha.xiaohashu.data.align.model.dto.LikeUnlikeNoteMqDTO;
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

/**
 * 消费点赞/取消点赞消息，把今日发生变更的笔记和作者分别写入日增量表。
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "rocketmq.consumer.enabled", havingValue = "true", matchIfMissing = true)
@RocketMQMessageListener(
        consumerGroup = "xiaohashu_group_data_align_" + MQConstants.TOPIC_LIKE_OR_UNLIKE,
        topic = MQConstants.TOPIC_LIKE_OR_UNLIKE)
public class TodayNoteLikeIncrementData2DBConsumer implements RocketMQListener<String> {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd");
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
        log.info("收到笔记点赞计数消息：{}", body);
        LikeUnlikeNoteMqDTO message = JsonUtils.parseObject(body, LikeUnlikeNoteMqDTO.class);
        if (message == null || message.getNoteId() == null || message.getCreatorId() == null) {
            log.warn("忽略字段不完整的点赞计数消息：{}", body);
            return;
        }

        String date = LocalDate.now().format(DATE_FORMATTER);
        recordNoteChange(date, message.getNoteId());
        recordAuthorChange(date, message.getCreatorId());
    }

    private void recordNoteChange(String date, Long noteId) {
        String bloomKey = RedisKeyConstants.buildBloomUserNoteLikeNoteIdListKey(date);
        if (mayExist(bloomKey, noteId)) {
            return;
        }
        String suffix = TableConstants.buildTableNameSuffix(date, Math.floorMod(noteId, tableShards));
        insertRecordMapper.insert2DataAlignNoteLikeCountTempTable(suffix, noteId);
        redisTemplate.execute(BLOOM_ADD_SCRIPT, Collections.singletonList(bloomKey), noteId);
    }

    private void recordAuthorChange(String date, Long creatorId) {
        String bloomKey = RedisKeyConstants.buildBloomUserNoteLikeUserIdListKey(date);
        if (mayExist(bloomKey, creatorId)) {
            return;
        }
        String suffix = TableConstants.buildTableNameSuffix(date, Math.floorMod(creatorId, tableShards));
        insertRecordMapper.insert2DataAlignUserLikeCountTempTable(suffix, creatorId);
        redisTemplate.execute(BLOOM_ADD_SCRIPT, Collections.singletonList(bloomKey), creatorId);
    }

    private boolean mayExist(String bloomKey, Long value) {
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setScriptSource(new ResourceScriptSource(
                new ClassPathResource("lua/bloom_today_note_like_check.lua")));
        script.setResultType(Long.class);
        Long result = redisTemplate.execute(script, Collections.singletonList(bloomKey), value);
        return Objects.equals(result, 1L);
    }
}
