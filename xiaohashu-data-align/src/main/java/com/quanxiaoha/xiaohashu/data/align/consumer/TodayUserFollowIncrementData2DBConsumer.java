package com.quanxiaoha.xiaohashu.data.align.consumer;

import com.quanxiaoha.framework.common.util.JsonUtils;
import com.quanxiaoha.xiaohashu.data.align.constant.MQConstants;
import com.quanxiaoha.xiaohashu.data.align.constant.RedisKeyConstants;
import com.quanxiaoha.xiaohashu.data.align.constant.TableConstants;
import com.quanxiaoha.xiaohashu.data.align.domain.mapper.InsertRecordMapper;
import com.quanxiaoha.xiaohashu.data.align.model.dto.FollowUnfollowMqDTO;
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

/** 消费关注/取关消息，分别记录源用户的关注数和目标用户的粉丝数变更。 */
@Slf4j
@Component
@ConditionalOnProperty(name = "rocketmq.consumer.enabled", havingValue = "true", matchIfMissing = true)
@RocketMQMessageListener(
        consumerGroup = "xiaohashu_group_data_align_" + MQConstants.TOPIC_COUNT_FOLLOWING,
        topic = MQConstants.TOPIC_COUNT_FOLLOWING)
public class TodayUserFollowIncrementData2DBConsumer implements RocketMQListener<String> {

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
        log.info("收到用户关注计数消息：{}", body);
        FollowUnfollowMqDTO message = JsonUtils.parseObject(body, FollowUnfollowMqDTO.class);
        if (message == null || message.getUserId() == null || message.getTargetUserId() == null) {
            log.warn("忽略字段不完整的关注计数消息：{}", body);
            return;
        }
        String date = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        recordFollowingChange(date, message.getUserId());
        recordFansChange(date, message.getTargetUserId());
    }

    private void recordFollowingChange(String date, Long userId) {
        String key = RedisKeyConstants.buildBloomUserFollowListKey(date);
        if (!mayExist(key, userId)) {
            String suffix = TableConstants.buildTableNameSuffix(date, Math.floorMod(userId, tableShards));
            insertRecordMapper.insert2DataAlignUserFollowingCountTempTable(suffix, userId);
            redisTemplate.execute(BLOOM_ADD_SCRIPT, Collections.singletonList(key), userId);
        }
    }

    private void recordFansChange(String date, Long targetUserId) {
        String key = RedisKeyConstants.buildBloomUserFansListKey(date);
        if (!mayExist(key, targetUserId)) {
            String suffix = TableConstants.buildTableNameSuffix(date, Math.floorMod(targetUserId, tableShards));
            insertRecordMapper.insert2DataAlignUserFansCountTempTable(suffix, targetUserId);
            redisTemplate.execute(BLOOM_ADD_SCRIPT, Collections.singletonList(key), targetUserId);
        }
    }

    private boolean mayExist(String key, Long value) {
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setScriptSource(new ResourceScriptSource(new ClassPathResource("lua/bloom_today_note_like_check.lua")));
        script.setResultType(Long.class);
        return Objects.equals(redisTemplate.execute(script, Collections.singletonList(key), value), 1L);
    }
}
