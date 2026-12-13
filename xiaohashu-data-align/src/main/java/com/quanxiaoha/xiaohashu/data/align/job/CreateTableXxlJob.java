package com.quanxiaoha.xiaohashu.data.align.job;

import com.quanxiaoha.xiaohashu.data.align.service.DailyTableInitializer;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * XXL-JOB 定时任务：提前创建明日的全部日增量计数表。
 */
@Slf4j
@Component
@RefreshScope
public class CreateTableXxlJob {

    @Resource
    private DailyTableInitializer dailyTableInitializer;

    @XxlJob("createTableJobHandler")
    public void createTableJobHandler() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        XxlJobHelper.log("开始创建明日增量表，日期：{}", tomorrow);
        // 复用启动初始化逻辑，确保定时任务与本地启动使用完全相同的建表规则。
        dailyTableInitializer.ensureTables(tomorrow);
        XxlJobHelper.log("明日增量表创建完成，日期：{}", tomorrow);
    }
}
