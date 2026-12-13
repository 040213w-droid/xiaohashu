package com.quanxiaoha.xiaohashu.data.align.job;

import com.quanxiaoha.xiaohashu.data.align.constant.TableConstants;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** 定时分片广播任务：对齐昨日发生变更的用户关注数。 */
@Slf4j
@Component
public class FollowingCountShardingXxlJob {

    @Resource
    private DailyCountAlignService alignService;

    @XxlJob("followingCountShardingJobHandler")
    public void followingCountShardingJobHandler() {
        int shardIndex = XxlJobHelper.getShardIndex();
        int shardTotal = XxlJobHelper.getShardTotal();
        String suffix = yesterdaySuffix(shardIndex);
        log.info("开始对齐关注数，分片 {}/{}, 表后缀：{}", shardIndex, shardTotal, suffix);
        int processed = alignService.alignFollowing(suffix);
        XxlJobHelper.log("关注数对齐完成，当前分片处理 {} 条记录", processed);
    }

    private String yesterdaySuffix(int shardIndex) {
        String date = LocalDate.now().minusDays(1).format(DateTimeFormatter.BASIC_ISO_DATE);
        return TableConstants.buildTableNameSuffix(date, shardIndex);
    }
}
