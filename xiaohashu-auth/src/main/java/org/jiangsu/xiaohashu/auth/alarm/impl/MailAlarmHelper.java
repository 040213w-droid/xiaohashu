package org.jiangsu.xiaohashu.auth.alarm.impl;

import lombok.extern.slf4j.Slf4j;
import org.jiangsu.xiaohashu.auth.alarm.AlarmInterface;

@Slf4j
public class MailAlarmHelper implements AlarmInterface {
    /**
     * 发送告警信息
     *
     * @param message
     * @return
     */
    @Override
    public boolean send(String message) {
        log.info("==> 发送邮件告警信息: {}", message);

        //业务逻辑....




        return false;
    }
}
