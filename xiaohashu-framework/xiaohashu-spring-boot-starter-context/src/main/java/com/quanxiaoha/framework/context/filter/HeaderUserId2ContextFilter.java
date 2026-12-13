package com.quanxiaoha.framework.context.filter;

import com.quanxiaoha.framework.common.constant.GlobalConstants;
import com.quanxiaoha.framework.context.LoginUserContextHolder;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 将请求头中的用户 ID 写入当前请求线程上下文。
 */
public class HeaderUserId2ContextFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String userId = request.getHeader(GlobalConstants.USER_ID);

        if (StringUtils.isBlank(userId)) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            // 保存网关或上游服务透传的用户 ID
            LoginUserContextHolder.setUserId(Long.valueOf(userId));
            filterChain.doFilter(request, response);
        } finally {
            // 请求结束后清理线程变量，避免线程复用导致用户数据串扰
            LoginUserContextHolder.clear();
        }
    }
}
