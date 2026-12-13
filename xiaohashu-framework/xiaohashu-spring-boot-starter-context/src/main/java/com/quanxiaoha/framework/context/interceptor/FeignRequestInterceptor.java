package com.quanxiaoha.framework.context.interceptor;

import com.quanxiaoha.framework.common.constant.GlobalConstants;
import com.quanxiaoha.framework.context.LoginUserContextHolder;
import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;

/**
 * @author: 犬小哈
 * @date: 2024/4/14 17:48
 * @version: v1.0.0
 * @description: Feign 请求拦截器
 **/
public class FeignRequestInterceptor implements RequestInterceptor {

    private static final Logger LOG = LoggerFactory.getLogger(FeignRequestInterceptor.class);

    @Override
    public void apply(RequestTemplate requestTemplate) {
        // 获取当前上下文中的用户 ID
        Long userId = LoginUserContextHolder.getUserId();

        // 若不为空，则添加到请求头中
        if (Objects.nonNull(userId)) {
            requestTemplate.header(GlobalConstants.USER_ID, String.valueOf(userId));
            LOG.info("########## feign 请求设置请求头 userId: {}", userId);
        }
    }
}
