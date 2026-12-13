package com.quanxiaoha.xiaohashu.data.align.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 读取 xxl.job 前缀下的执行器配置。
 */
@Data
@Component
@ConfigurationProperties(prefix = XxlJobProperties.PREFIX)
public class XxlJobProperties {

    public static final String PREFIX = "xxl.job";

    private String adminAddresses;
    private String accessToken;
    private String appName;
    private String ip;
    private int port;
    private String logPath;
    private int logRetentionDays = 30;
}
