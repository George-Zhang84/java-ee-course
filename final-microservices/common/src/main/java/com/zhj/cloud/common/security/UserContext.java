package com.zhj.cloud.common.security;

/**
 * @brief 线程级用户上下文
 *
 * 由 {@code RequestContextFilter} 在请求进入时写入、请求结束时清理；
 * Service 层通过 {@link #get()} 读取当前用户，避免把 userId 一层层往下传参。
 *
 * <p><b>注意</b>：只适用于 Servlet 的"一请求一线程"模型；
 * Gateway 是响应式的，不得使用本类（它自己有请求级的 exchange 属性）。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public final class UserContext {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    private UserContext() {
        throw new IllegalStateException("工具类禁止实例化");
    }

    /**
     * @brief 写入当前请求的用户
     * @param user 登录用户，允许为 null 表示匿名
     */
    public static void set(LoginUser user) {
        if (user == null) {
            HOLDER.remove();
        } else {
            HOLDER.set(user);
        }
    }

    /**
     * @brief 读取当前请求的用户
     * @return 未登录时返回 null
     */
    public static LoginUser get() {
        return HOLDER.get();
    }

    /**
     * @brief 读取当前用户 id
     * @return 未登录时返回 null
     */
    public static Long userId() {
        LoginUser user = HOLDER.get();
        return user == null ? null : user.getUserId();
    }

    /**
     * @brief 是否已认证
     * @return 已认证返回 true
     */
    public static boolean isAuthenticated() {
        return HOLDER.get() != null;
    }

    /**
     * @brief 清理上下文，必须在请求结束的 finally 中调用，防止线程池串号
     */
    public static void clear() {
        HOLDER.remove();
    }
}
