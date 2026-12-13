package com.quanxiaoha.xiaohashu.user.biz.filter;

import com.quanxiaoha.framework.common.constant.GlobalConstants;
import com.quanxiaoha.framework.context.LoginUserContextHolder;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 将网关透传的用户 ID 写入当前请求线程的登录上下文。
 */
@Component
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
            // 保存网关透传的当前登录用户 ID。
            LoginUserContextHolder.setUserId(Long.valueOf(userId));
            filterChain.doFilter(request, response);
        } finally {
            // 清理线程变量，避免 Tomcat 线程复用造成用户数据串扰。
            LoginUserContextHolder.clear();
        }
    }
}
