package org.jiangsu.xiaohashu.auth.alarm;

import com.alibaba.druid.util.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.annotation.Configuration;
import org.jiangsu.xiaohashu.auth.alarm.impl.MailAlarmHelper;
import org.jiangsu.xiaohashu.auth.alarm.impl.SmsAlarmHelper;
import org.springframework.context.annotation.Bean;

@Configuration
public class AlarmConfig {

    @Bean
    @RefreshScope  //配置变更时重建Bean，重新注入最新值
    public AlarmInterface alarmHelper(@Value("${alarm.type}") String alarmType) {
        // 根据配置文件中的告警类型，初始化选择不同的告警实现类
        if (StringUtils.equals("sms", alarmType)) {
            return new SmsAlarmHelper();
        } else if (StringUtils.equals("mail", alarmType)) {
            return new MailAlarmHelper();
        } else {
            throw new IllegalArgumentException("错误的告警类型...");
        }
    }
}
