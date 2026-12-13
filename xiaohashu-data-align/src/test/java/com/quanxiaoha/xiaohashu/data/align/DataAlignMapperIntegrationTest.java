package com.quanxiaoha.xiaohashu.data.align;

import com.quanxiaoha.xiaohashu.data.align.domain.mapper.CreateTableMapper;
import com.quanxiaoha.xiaohashu.data.align.domain.mapper.DeleteTableMapper;
import com.quanxiaoha.xiaohashu.data.align.domain.mapper.InsertRecordMapper;
import com.quanxiaoha.xiaohashu.data.align.domain.mapper.SelectMapper;
import com.quanxiaoha.xiaohashu.data.align.domain.mapper.UpdateMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scripting.support.ResourceScriptSource;
import org.springframework.test.context.ActiveProfiles;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证动态表名 XML、七类建表 SQL 以及增量记录的读写是否可用。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "rocketmq.consumer.enabled=false",
        "spring.cloud.nacos.discovery.enabled=false",
        "xxl.job.admin-addresses=",
        "xxl.job.port=10003"
})
@ActiveProfiles("dev")
class DataAlignMapperIntegrationTest {

    private static final String TEST_SUFFIX = "20991231_99";

    @Autowired
    private CreateTableMapper createTableMapper;
    @Autowired
    private DeleteTableMapper deleteTableMapper;
    @Autowired
    private InsertRecordMapper insertRecordMapper;
    @Autowired
    private SelectMapper selectMapper;
    @Autowired
    private UpdateMapper updateMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @Test
    void shouldCreateAndOperateAllDailyTables() {
        try {
            createAllTables();

            Integer tableCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.tables "
                            + "WHERE table_schema = DATABASE() AND table_name LIKE 't_data_align_%_temp_20991231_99'",
                    Integer.class);
            assertThat(tableCount).isEqualTo(7);

            Integer userIdColumn = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE() "
                            + "AND table_name = 't_data_align_note_publish_count_temp_20991231_99' "
                            + "AND column_name = 'user_id'",
                    Integer.class);
            assertThat(userIdColumn).isEqualTo(1);

            insertRecordMapper.insert2DataAlignUserFollowingCountTempTable(TEST_SUFFIX, 10001L);
            insertRecordMapper.insert2DataAlignUserFansCountTempTable(TEST_SUFFIX, 10002L);
            insertRecordMapper.insert2DataAlignNoteCollectCountTempTable(TEST_SUFFIX, 10003L);
            insertRecordMapper.insert2DataAlignUserCollectCountTempTable(TEST_SUFFIX, 10004L);
            insertRecordMapper.insert2DataAlignUserLikeCountTempTable(TEST_SUFFIX, 10005L);
            insertRecordMapper.insert2DataAlignNoteLikeCountTempTable(TEST_SUFFIX, 10006L);
            insertRecordMapper.insert2DataAlignUserNotePublishCountTempTable(TEST_SUFFIX, 10007L);
            assertThat(selectMapper.selectBatchFromDataAlignFollowingCountTempTable(TEST_SUFFIX, 10))
                    .containsExactly(10001L);
            assertThat(selectMapper.selectBatchFromDataAlignFansCountTempTable(TEST_SUFFIX, 10)).containsExactly(10002L);
            assertThat(selectMapper.selectBatchFromDataAlignNoteCollectCountTempTable(TEST_SUFFIX, 10)).containsExactly(10003L);
            assertThat(selectMapper.selectBatchFromDataAlignUserCollectCountTempTable(TEST_SUFFIX, 10)).containsExactly(10004L);
            assertThat(selectMapper.selectBatchFromDataAlignUserLikeCountTempTable(TEST_SUFFIX, 10)).containsExactly(10005L);
            assertThat(selectMapper.selectBatchFromDataAlignNoteLikeCountTempTable(TEST_SUFFIX, 10)).containsExactly(10006L);
            assertThat(selectMapper.selectBatchFromDataAlignNotePublishCountTempTable(TEST_SUFFIX, 10)).containsExactly(10007L);

            // 使用不存在的无符号 ID 验证全部统计和更新 SQL，不改动真实业务数据。
            assertThat(selectMapper.selectCountFromFollowingTableByUserId(-1L)).isZero();
            assertThat(selectMapper.selectCountFromFansTableByUserId(-1L)).isZero();
            assertThat(selectMapper.selectCountFromNoteCollectTableByNoteId(-1L)).isZero();
            assertThat(selectMapper.selectUserReceivedCollectCountByUserId(-1L)).isZero();
            assertThat(selectMapper.selectUserReceivedLikeCountByUserId(-1L)).isZero();
            assertThat(selectMapper.selectNotePublishCountByUserId(-1L)).isZero();
            assertThat(selectMapper.selectCountFromNoteLikeTableByNoteId(-1L)).isZero();
            assertThat(updateMapper.updateUserFollowingTotalByUserId(-1L, 0)).isZero();
            assertThat(updateMapper.updateUserFansTotalByUserId(-1L, 0)).isZero();
            assertThat(updateMapper.updateUserCollectTotalByUserId(-1L, 0)).isZero();
            assertThat(updateMapper.updateUserLikeTotalByUserId(-1L, 0)).isZero();
            assertThat(updateMapper.updateUserNoteTotalByUserId(-1L, 0)).isZero();
            assertThat(updateMapper.updateNoteCollectTotalByNoteId(-1L, 0)).isZero();
            assertThat(updateMapper.updateNoteLikeTotalByNoteId(-1L, 0)).isZero();
        } finally {
            deleteAllTables();
        }
    }

    @Test
    void shouldUseRedisBloomForIdempotentCheck() {
        String key = "codex:chapter19:integration-test";
        redisTemplate.delete(key);
        try {
            DefaultRedisScript<Long> checkScript = new DefaultRedisScript<>();
            checkScript.setScriptSource(new ResourceScriptSource(
                    new ClassPathResource("lua/bloom_today_note_like_check.lua")));
            checkScript.setResultType(Long.class);
            RedisScript<Long> addScript = RedisScript.of(
                    "return redis.call('BF.ADD', KEYS[1], ARGV[1])", Long.class);

            assertThat(redisTemplate.execute(checkScript, Collections.singletonList(key), 10001L)).isZero();
            assertThat(redisTemplate.execute(addScript, Collections.singletonList(key), 10001L)).isEqualTo(1L);
            assertThat(redisTemplate.execute(checkScript, Collections.singletonList(key), 10001L)).isEqualTo(1L);
        } finally {
            redisTemplate.delete(key);
        }
    }

    private void createAllTables() {
        createTableMapper.createDataAlignFollowingCountTempTable(TEST_SUFFIX);
        createTableMapper.createDataAlignFansCountTempTable(TEST_SUFFIX);
        createTableMapper.createDataAlignNoteCollectCountTempTable(TEST_SUFFIX);
        createTableMapper.createDataAlignUserCollectCountTempTable(TEST_SUFFIX);
        createTableMapper.createDataAlignUserLikeCountTempTable(TEST_SUFFIX);
        createTableMapper.createDataAlignNoteLikeCountTempTable(TEST_SUFFIX);
        createTableMapper.createDataAlignNotePublishCountTempTable(TEST_SUFFIX);
    }

    private void deleteAllTables() {
        deleteTableMapper.deleteDataAlignFollowingCountTempTable(TEST_SUFFIX);
        deleteTableMapper.deleteDataAlignFansCountTempTable(TEST_SUFFIX);
        deleteTableMapper.deleteDataAlignNoteCollectCountTempTable(TEST_SUFFIX);
        deleteTableMapper.deleteDataAlignUserCollectCountTempTable(TEST_SUFFIX);
        deleteTableMapper.deleteDataAlignUserLikeCountTempTable(TEST_SUFFIX);
        deleteTableMapper.deleteDataAlignNoteLikeCountTempTable(TEST_SUFFIX);
        deleteTableMapper.deleteDataAlignNotePublishCountTempTable(TEST_SUFFIX);
    }
}
