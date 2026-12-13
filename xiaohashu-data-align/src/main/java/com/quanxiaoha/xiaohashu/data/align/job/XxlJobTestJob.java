package com.quanxiaoha.xiaohashu.data.align.job;

import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** 用于验证 XXL-JOB 执行器是否接入成功的测试任务。 */
@Slf4j
@Component
public class XxlJobTestJob {

    @XxlJob("testJobHandler")
    public void execute() {
        String message = "XXL-JOB 测试任务执行成功";
        log.info(message);
        XxlJobHelper.log(message);
    }
}
