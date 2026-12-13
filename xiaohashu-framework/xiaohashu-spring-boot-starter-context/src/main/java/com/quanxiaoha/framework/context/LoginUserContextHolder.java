package com.quanxiaoha.framework.context;

/**
 * 登录用户上下文，用于在当前请求线程中保存用户 ID。
 */
public final class LoginUserContextHolder {
    private static final ThreadLocal<Long> USER_ID_HOLDER = new ThreadLocal<>();

    private LoginUserContextHolder() {
    }

    /**
     * 保存当前登录用户 ID。
     *
     * @param userId 用户 ID
     */
    public static void setUserId(Long userId) {
        USER_ID_HOLDER.set(userId);
    }

    /**
     * 获取当前登录用户 ID。
     *
     * @return 用户 ID
     */
    public static Long getUserId() {
        return USER_ID_HOLDER.get();
    }

    /**
     * 清理当前线程的用户上下文，避免线程复用时数据串扰。
     */
    public static void clear() {
        USER_ID_HOLDER.remove();
    }
}
