package com.quanxiaoha.xiaohashu.data.align.job;

import com.quanxiaoha.xiaohashu.data.align.constant.TableConstants;
import com.quanxiaoha.xiaohashu.data.align.domain.mapper.DeleteTableMapper;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import jakarta.annotation.Resource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * XXL-JOB 定时任务：删除最近一个月内已经完成对齐的日增量临时表。
 * 该任务只注册处理器，不会在应用启动时自动删表。
 */
@Component
@RefreshScope
public class DeleteTableXxlJob {

    @Value("${table.shards:1}")
    private int tableShards;
    @Resource
    private DeleteTableMapper deleteTableMapper;

    @XxlJob("deleteTableJobHandler")
    public void deleteTableJobHandler() {
        XxlJobHelper.log("开始删除最近一个月的日增量临时表");
        LocalDate cursor = LocalDate.now();
        LocalDate endDate = cursor.minusMonths(1);

        while (cursor.isAfter(endDate)) {
            cursor = cursor.minusDays(1);
            String date = cursor.format(DateTimeFormatter.BASIC_ISO_DATE);
            for (int shard = 0; shard < tableShards; shard++) {
                String suffix = TableConstants.buildTableNameSuffix(date, shard);
                deleteTableMapper.deleteDataAlignFollowingCountTempTable(suffix);
                deleteTableMapper.deleteDataAlignFansCountTempTable(suffix);
                deleteTableMapper.deleteDataAlignNoteCollectCountTempTable(suffix);
                deleteTableMapper.deleteDataAlignUserCollectCountTempTable(suffix);
                deleteTableMapper.deleteDataAlignUserLikeCountTempTable(suffix);
                deleteTableMapper.deleteDataAlignNoteLikeCountTempTable(suffix);
                deleteTableMapper.deleteDataAlignNotePublishCountTempTable(suffix);
                XxlJobHelper.log("已处理表名后缀：{}", suffix);
            }
        }
        XxlJobHelper.log("最近一个月的日增量临时表删除完成");
    }
}
