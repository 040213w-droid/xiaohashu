package com.quanxiaoha.xiaohashu.data.align.service;

import com.quanxiaoha.xiaohashu.data.align.constant.TableConstants;
import com.quanxiaoha.xiaohashu.data.align.domain.mapper.CreateTableMapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * 统一负责创建数据对齐服务需要的日增量临时表。
 *
 * <p>实现 {@link SmartInitializingSingleton}，可以在 RocketMQ 消费容器开始拉取消息前
 * 先准备好当天的表，避免服务重启或 XXL-JOB 未执行时出现“表不存在”。</p>
 */
@Slf4j
@Component
public class DailyTableInitializer implements SmartInitializingSingleton {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.BASIC_ISO_DATE;

    @Value("${table.shards:1}")
    private int tableShards;

    @Resource
    private CreateTableMapper createTableMapper;

    @Override
    public void afterSingletonsInstantiated() {
        // 当天表用于立即消费积压消息，明天表用于跨零点后无缝继续消费。
        ensureTables(LocalDate.now());
        ensureTables(LocalDate.now().plusDays(1));
    }

    /** 创建指定日期、全部分片对应的七类临时表；重复调用是安全的。 */
    public void ensureTables(LocalDate date) {
        if (tableShards < 1) {
            throw new IllegalArgumentException("table.shards 必须大于 0");
        }

        String dateText = date.format(DATE_FORMATTER);
        for (int hashKey = 0; hashKey < tableShards; hashKey++) {
            String suffix = TableConstants.buildTableNameSuffix(dateText, hashKey);
            createTableMapper.createDataAlignFollowingCountTempTable(suffix);
            createTableMapper.createDataAlignFansCountTempTable(suffix);
            createTableMapper.createDataAlignNoteCollectCountTempTable(suffix);
            createTableMapper.createDataAlignUserCollectCountTempTable(suffix);
            createTableMapper.createDataAlignUserLikeCountTempTable(suffix);
            createTableMapper.createDataAlignNoteLikeCountTempTable(suffix);
            createTableMapper.createDataAlignNotePublishCountTempTable(suffix);
            log.info("已创建或确认日增量表，表名后缀：{}", suffix);
        }
    }
}
