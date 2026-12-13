package com.quanxiaoha.xiaoha.gateway.filter;

import cn.dev33.satoken.stp.StpUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
@Slf4j
public class AddUserId2HeaderFilter implements GlobalFilter {
//    GlobalFilter : 这是一个全局过滤器接口，会对所有通过网关的请求生效。
//    ServerWebExchange exchange：表示当前的 HTTP 请求和响应的上下文，包括请求头、请求体、响应头、响应体等信息。可以通过它来获取和修改请求和响应。
//    GatewayFilterChain chain：代表网关过滤器链，通过调用 chain.filter(exchange) 方法可以将请求传递给下一个过滤器进行处理。
//    chain.filter(exchange) : 将请求传递给过滤器链中的下一个过滤器进行处理。当前没有对请求进行任何修改。

    /**
     * 请求头中，用户 ID 的键
     */
    private static final String HEADER_USER_ID = "userId";
    private static final String BEARER_PREFIX = "Bearer ";

    /**
     * Process the Web request and (optionally) delegate to the next {@code WebFilter}
     * through the given {@link GatewayFilterChain}.
     *
     * @param exchange the current server exchange
     * @param chain    provides a way to delegate to the next filter
     * @return {@code Mono<Void>} to indicate when request processing is complete
     */
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String authorization = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (!StringUtils.hasText(authorization) || !authorization.startsWith(BEARER_PREFIX)) {
            // 公开接口允许匿名访问，没有 Token 时不添加 userId，直接交给下游处理。
            return chain.filter(exchange);
        }

        String tokenValue = authorization.substring(BEARER_PREFIX.length()).trim();
        Object loginId = StpUtil.getLoginIdByToken(tokenValue);
        if (loginId == null) {
            return chain.filter(exchange);
        }

        /*
         * 不依赖 Reactor 上下文读取当前用户，而是根据请求携带的 Token 直接查询登录 ID。
         * 这样无论 Gateway GlobalFilter 与 SaReactorFilter 的执行顺序如何，下游都能收到稳定的 userId。
         */
        ServerWebExchange newExchange = exchange.mutate()
                .request(builder -> builder.headers(headers -> {
                    // 防止客户端伪造 userId：先删除原值，再写入由有效 Token 解析出的真实用户 ID。
                    headers.remove(HEADER_USER_ID);
                    headers.add(HEADER_USER_ID, loginId.toString());
                }))
                .build();

        log.debug("Gateway 已向下游注入登录用户 ID: {}", loginId);
        return chain.filter(newExchange);
    }
}
