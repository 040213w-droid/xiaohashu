package com.quanxiaoha.xiaohashu.search.biz.canal;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Canal 配置读取类，对应教程第 22.2 节。
 */
@Data
@Component
@ConfigurationProperties(prefix = CanalProperties.PREFIX)
public class CanalProperties {

    public static final String PREFIX = "canal";

    /** Canal 连接地址。 */
    private String address;
    /** 数据目标。 */
    private String destination;
    /** 用户名。 */
    private String username;
    /** 密码。 */
    private String password;
    /** 订阅规则。 */
    private String subscribe;
    /** 一批次拉取数据量，默认 1000 条。 */
    private int batchSize = 1000;
}
