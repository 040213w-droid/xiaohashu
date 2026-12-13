package com.quanxiaoha.framework.context.config;

import com.quanxiaoha.framework.context.filter.HeaderUserId2ContextFilter;
import com.quanxiaoha.framework.context.interceptor.FeignRequestInterceptor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * 上下文组件自动配置。
 */
@AutoConfiguration
public class FeignContextAutoConfiguration {

    /**
     * 注册 Feign 请求拦截器，使用户 ID 自动透传给下游服务。
     *
     * @return Feign 请求拦截器
     */
    @Bean
    public FeignRequestInterceptor feignRequestInterceptor() {
        return new FeignRequestInterceptor();
    }

    /**
     * 注册请求头用户 ID 过滤器，使下游服务能够读取透传的用户 ID。
     *
     * @return 用户上下文过滤器
     */
    @Bean
    public HeaderUserId2ContextFilter contextHeaderUserId2ContextFilter() {
        return new HeaderUserId2ContextFilter();
    }
}
