package com.quanxiaoha.xiaoha.gateway.auth;

import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.exception.NotRoleException;
import cn.dev33.satoken.reactor.filter.SaReactorFilter;
import cn.dev33.satoken.router.SaRouter;
import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.util.SaResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * @description: [Sa-Token 权限认证] 配置类
 **/
@Slf4j
@Configuration
public class SaTokenConfigure {
    /**
     * 无需登录即可访问的只读接口。
     *
     * <p>发现页、搜索页和他人主页本身是公开内容；点赞、发布、修改资料等写接口仍会进入登录校验。</p>
     */
    private static final String[] PUBLIC_PATHS = {
            "/auth/login",
            "/auth/verification/code/send",
            "/note/channel/list",
            "/note/discover/note/list",
            "/note/note/detail",
            // 未登录用户打开详情页时也需要读取状态，业务层会统一返回未点赞、未收藏。
            "/note/note/isLikedAndCollectedData",
            "/note/profile/note/list",
            "/note/topic/list",
            "/search/search/**",
            "/user/user/profile",
            "/relation/relation/following/list",
            "/relation/relation/fans/list",
            "/comment/comment/list",
            "/comment/comment/child/list"
    };

    // 注册 Sa-Token全局过滤器
    @Bean
    public SaReactorFilter getSaReactorFilter() {
        return new SaReactorFilter()
                // 拦截地址
                .addInclude("/**")    /* 拦截全部path */
                // 鉴权方法：每次访问进入
                .setAuth(obj -> {
                    log.info("==================> SaReactorFilter, Path: {}", SaHolder.getRequest().getRequestPath());
                    // 登录校验
                    SaRouter.match("/**") // 默认保护全部路由
                            .notMatch(PUBLIC_PATHS) // 公开只读接口允许匿名访问
                            .check(r -> StpUtil.checkLogin()) // 校验是否登录
                    ;

                    // 权限认证 -- 不同模块, 校验不同权限
                    SaRouter.match("/auth/logout", r -> StpUtil.checkLogin());
                    // SaRouter.match("/admin/**", r -> StpUtil.checkPermission("admin"));
                    // SaRouter.match("/goods/**", r -> StpUtil.checkPermission("goods"));
                    // SaRouter.match("/orders/**", r -> StpUtil.checkPermission("orders"));

                    // 更多匹配 ...  */
                })
                // 异常处理方法：每次setAuth函数出现异常时进入
                .setError(e -> {
                    // return SaResult.error(e.getMessage());
                    // 手动抛出异常，抛给全局异常处理器
                    if (e instanceof NotLoginException) { // 未登录异常
                        throw new NotLoginException(e.getMessage(), null, null);
                    } else if (e instanceof NotPermissionException || e instanceof NotRoleException) { // 权限不足，或不具备角色，统一抛出权限不足异常
                        throw new NotPermissionException(e.getMessage());
                    } else { // 其他异常，则抛出一个运行时异常
                        throw new RuntimeException(e.getMessage());
                    }
                })
                ;
    }
}
