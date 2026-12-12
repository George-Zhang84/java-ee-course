package com.zhj.cloud.common.constant;

/**
 * @brief Redis 键名规范
 *
 * 统一用 {@code trade:} 前缀 + 业务域 + 语义名，避免与其它应用共用实例时键冲突。
 * 所有键都必须带 TTL（黑名单随令牌过期、计数随窗口过期），防止内存无限增长。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public final class RedisKeys {

    /** @brief 全局前缀 */
    public static final String PREFIX = "trade:";

    /** @brief 令牌黑名单：trade:auth:blacklist:{tokenSha256} */
    public static final String TOKEN_BLACKLIST = PREFIX + "auth:blacklist:";

    /** @brief 登录失败计数：trade:auth:fail:{username} */
    public static final String LOGIN_FAIL = PREFIX + "auth:fail:";

    /** @brief 幂等键：trade:idem:{bizType}:{key}（B7 使用） */
    public static final String IDEMPOTENT = PREFIX + "idem:";

    /** @brief 用户令牌有效起始时间戳（毫秒）：登录时间早于此值的令牌强制失效 */
    public static final String TOKEN_VALID_AFTER = PREFIX + "auth:valid-after:";

    private RedisKeys() {
        throw new IllegalStateException("常量类禁止实例化");
    }
}
