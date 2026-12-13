package com.quanxiaoha.xiaohashu.oss.api.config;

import feign.codec.Encoder;
import feign.form.spring.SpringFormEncoder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Feign 表单请求配置。
 *
 * <p>为 Feign 客户端提供 multipart/form-data 编码器，支持服务间传递 MultipartFile。</p>
 */
@Configuration
public class FormFeignConfig {

    /**
     * 创建用于表单文件上传的编码器。
     *
     * @return Feign 表单编码器
     */
    @Bean
    public Encoder feignFormEncoder() {
        return new SpringFormEncoder();
    }
}
