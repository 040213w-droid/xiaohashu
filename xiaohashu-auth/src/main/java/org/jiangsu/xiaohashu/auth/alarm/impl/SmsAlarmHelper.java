package org.jiangsu.xiaohashu.auth.alarm.impl;

import lombok.extern.slf4j.Slf4j;
import org.jiangsu.xiaohashu.auth.alarm.AlarmInterface;

/**
 * 短信通知实现类
 */
@Slf4j
public class SmsAlarmHelper implements AlarmInterface {
    /**
     * 发送告警信息
     *
     * @param message
     * @return
     */
    @Override
    public boolean send(String message) {
        log.info("短信发送：{}", message);

        //业务逻辑....



        return false;
    }
}
