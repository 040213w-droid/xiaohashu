package org.jiangsu.xiaohashu.auth.sms;


import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;


@Data
@Component
@ConfigurationProperties(prefix = "aliyun.access-key")
public class AliyunAccessKeyProperties {

    // 阿里云
    private String accessKeyId;

    private String accessKeySecret;

}
