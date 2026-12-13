package com.quanxiaoha.xiaohashu.data.align.job;

import com.quanxiaoha.xiaohashu.data.align.constant.TableConstants;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** 定时分片广播任务：对齐昨日发生变更的笔记点赞数。 */
@Slf4j
@Component
public class NoteLikeCountShardingXxlJob {
    @Resource
    private DailyCountAlignService alignService;

    @XxlJob("noteLikeCountShardingJobHandler")
    public void noteLikeCountShardingJobHandler() {
        int shardIndex = XxlJobHelper.getShardIndex();
        int shardTotal = XxlJobHelper.getShardTotal();
        String date = LocalDate.now().minusDays(1).format(DateTimeFormatter.BASIC_ISO_DATE);
        String suffix = TableConstants.buildTableNameSuffix(date, shardIndex);
        log.info("开始对齐笔记点赞数，分片 {}/{}, 表后缀：{}", shardIndex, shardTotal, suffix);
        int processed = alignService.alignNoteLike(suffix);
        XxlJobHelper.log("笔记点赞数对齐完成，当前分片处理 {} 条记录", processed);
    }
}
