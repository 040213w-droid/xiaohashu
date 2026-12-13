package com.quanxiaoha.xiaohashu.data.align.job;

import com.quanxiaoha.xiaohashu.data.align.constant.TableConstants;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.function.ToIntFunction;

/** 完成教程课后练习中的其余五种计数分片对齐任务。 */
@Component
public class OtherCountShardingXxlJob {
    @Resource
    private DailyCountAlignService alignService;

    @XxlJob("fansCountShardingJobHandler")
    public void alignFans() { execute("粉丝数", alignService::alignFans); }

    @XxlJob("noteCollectCountShardingJobHandler")
    public void alignNoteCollect() { execute("笔记收藏数", alignService::alignNoteCollect); }

    @XxlJob("userCollectCountShardingJobHandler")
    public void alignUserCollect() { execute("用户获收藏数", alignService::alignUserCollect); }

    @XxlJob("userLikeCountShardingJobHandler")
    public void alignUserLike() { execute("用户获点赞数", alignService::alignUserLike); }

    @XxlJob("notePublishCountShardingJobHandler")
    public void alignNotePublish() { execute("用户笔记发布数", alignService::alignNotePublish); }

    private void execute(String dimension, ToIntFunction<String> action) {
        int shardIndex = XxlJobHelper.getShardIndex();
        String date = LocalDate.now().minusDays(1).format(DateTimeFormatter.BASIC_ISO_DATE);
        String suffix = TableConstants.buildTableNameSuffix(date, shardIndex);
        int processed = action.applyAsInt(suffix);
        XxlJobHelper.log("{}对齐完成，当前分片处理 {} 条记录", dimension, processed);
    }
}
