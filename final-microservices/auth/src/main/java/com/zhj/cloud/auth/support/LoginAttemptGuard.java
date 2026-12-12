package com.zhj.cloud.auth.support;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.zhj.cloud.common.constant.RedisKeys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * @brief 登录失败守卫（Redis 原子计数 + 本地降级）
 *
 * 同一用户名 5 分钟内连续失败 5 次即锁定，抵御暴力破解；登录成功立即清零。
 *
 * <p>为什么计数不放数据库：每次登录失败都 UPDATE 会放大写压力，而锁定语义只需要
 * "窗口内计数"，Redis 的 {@code INCR + EXPIRE} 一条命令就能原子完成。
 * Redis 不可用时降级为进程内计数（单实例演示仍有效，多实例会各算各的）。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Component
public class LoginAttemptGuard {

    private static final Logger log = LoggerFactory.getLogger(LoginAttemptGuard.class);

    /** @brief 允许的连续失败次数 */
    public static final int MAX_ATTEMPTS = 5;

    /** @brief 统计窗口 */
    public static final Duration WINDOW = Duration.ofMinutes(5);

    private final StringRedisTemplate redis;

    private final Cache<String, AtomicInteger> localFallback = Caffeine.newBuilder()
            .expireAfterWrite(WINDOW.toMinutes(), TimeUnit.MINUTES)
            .maximumSize(10_000)
            .build();

    public LoginAttemptGuard(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /**
     * @brief 是否已被锁定
     * @param username 登录名
     * @return 锁定返回 true
     */
    public boolean isBlocked(String username) {
        String key = key(username);
        try {
            String value = redis.opsForValue().get(key);
            if (value == null) {
                return false;
            }
            return Integer.parseInt(value) >= MAX_ATTEMPTS;
        } catch (Exception ex) {
            log.warn("登录失败计数读取 Redis 失败，降级本地计数：{}", ex.getMessage());
            AtomicInteger counter = localFallback.getIfPresent(normalize(username));
            return counter != null && counter.get() >= MAX_ATTEMPTS;
        }
    }

    /**
     * @brief 记录一次失败
     * @param username 登录名
     */
    public void recordFailure(String username) {
        String key = key(username);
        try {
            Long count = redis.opsForValue().increment(key);
            if (count != null && count == 1L) {
                redis.expire(key, WINDOW);
            }
        } catch (Exception ex) {
            log.warn("登录失败计数写入 Redis 失败，降级本地计数：{}", ex.getMessage());
            localFallback.get(normalize(username), k -> new AtomicInteger()).incrementAndGet();
        }
    }

    /**
     * @brief 登录成功后清零
     * @param username 登录名
     */
    public void reset(String username) {
        localFallback.invalidate(normalize(username));
        try {
            redis.delete(key(username));
        } catch (Exception ex) {
            log.warn("登录失败计数清零失败：{}", ex.getMessage());
        }
    }

    /**
     * @brief 构造 Redis 键
     * @param username 登录名
     * @return 键名
     */
    private String key(String username) {
        return RedisKeys.LOGIN_FAIL + normalize(username);
    }

    /**
     * @brief 计数键归一化：去空白并转小写
     *
     * MySQL 默认排序规则对用户名大小写不敏感，{@code Buyer2} 与 {@code buyer2} 登录的是同一个账号；
     * 计数键若区分大小写，攻击者换着大小写就能绕过 5 次锁定。
     *
     * @param username 原始用户名
     * @return 归一化后的用户名
     */
    static String normalize(String username) {
        return username == null ? "" : username.trim().toLowerCase(java.util.Locale.ROOT);
    }
}
