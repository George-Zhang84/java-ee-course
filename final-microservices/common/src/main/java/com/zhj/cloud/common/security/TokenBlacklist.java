package com.zhj.cloud.common.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.zhj.cloud.common.constant.RedisKeys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.concurrent.TimeUnit;

/**
 * @brief 令牌黑名单（Redis 为准 + Caffeine 本地缓存）
 *
 * JWT 无状态，签发后无法撤回。退出登录、修改密码后必须让旧令牌立即失效，
 * 否则"退出"只是前端删了本地存储，令牌仍可被重放。
 *
 * <p><b>三级策略</b>：
 * <ol>
 *   <li><b>阳性缓存</b>：只缓存"已吊销"的结论（TTL 10 秒）。阴性结果<b>不缓存</b>，
 *       否则退出登录后本地缓存还会放行最多 10 秒——安全语义不能打折扣；</li>
 *   <li><b>故障短路</b>：Redis 异常时置 30 秒降级开关，期间不再尝试连接，
 *       避免每个请求都等一次连接超时把网关卡死；</li>
 *   <li><b>fail-open</b>：降级期间按"未吊销"放行。令牌本身仍要验签与验过期，
 *       放行只会让刚退出的令牌在故障窗口内可用，而 fail-closed 会让全站无法访问。</li>
 * </ol>
 *
 * <p>键使用令牌的 SHA-256 摘要而不是明文：Redis 里不留可直接使用的凭证，
 * 也避免键过长（JWT 约 600 字节）。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public class TokenBlacklist {

    private static final Logger log = LoggerFactory.getLogger(TokenBlacklist.class);

    /** @brief 阳性结果本地缓存时长 */
    private static final long LOCAL_TTL_SECONDS = 10L;

    /** @brief 本地缓存容量上限 */
    private static final long LOCAL_MAX_SIZE = 10_000L;

    /** @brief Redis 故障后的短路时长 */
    private static final long DEGRADED_TTL_SECONDS = 30L;

    private static final String DEGRADED_KEY = "__redis_degraded__";

    private final StringRedisTemplate redis;

    /** @brief 只存 revoked=true 的结论 */
    private final Cache<String, Boolean> revokedCache = Caffeine.newBuilder()
            .expireAfterWrite(LOCAL_TTL_SECONDS, TimeUnit.SECONDS)
            .maximumSize(LOCAL_MAX_SIZE)
            .build();

    /** @brief Redis 故障短路开关 */
    private final Cache<String, Boolean> degradedCache = Caffeine.newBuilder()
            .expireAfterWrite(DEGRADED_TTL_SECONDS, TimeUnit.SECONDS)
            .maximumSize(1)
            .build();

    public TokenBlacklist(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /**
     * @brief 令指定用户在某时刻之前签发的全部令牌失效
     *
     * 用于"管理员重置密码"、"管理员禁用账号"场景：此时不知道用户持有哪些令牌，
     * 只能在 Redis 记录一个"有效起始时间戳"，网关/服务在解析 JWT 后对照检查。
     *
     * <p>JWT 的 iat 只精确到秒，因此截止时间向下取整到秒：同一秒内重新登录拿到的新令牌
     * 不会被误杀；代价是与吊销发生在同一秒内签发的旧令牌仍然有效（窗口不超过 1 秒）。
     *
     * @param userId 用户 id
     * @param validAfterMillis 该时间之前签发的令牌一律视为已吊销（通常填当前时刻）
     * @param expireMs 记录在 Redis 中的 TTL（取令牌最长有效期，过期后旧令牌本身也已失效）
     */
    public void invalidateUser(Long userId, long validAfterMillis, long expireMs) {
        if (userId == null) {
            return;
        }
        String key = RedisKeys.TOKEN_VALID_AFTER + userId;
        long cutoff = validAfterMillis / 1000L * 1000L;
        try {
            redis.opsForValue().set(key, String.valueOf(cutoff), Duration.ofMillis(expireMs));
            log.info("用户令牌批量失效 userId={} validAfter={}", userId, validAfterMillis);
        } catch (Exception ex) {
            log.warn("用户令牌批量失效写入 Redis 失败 userId={}：{}", userId, ex.getMessage());
        }
    }

    /**
     * @brief 检查此令牌是否因用户级别失效策略而无效
     * @param userId 用户 id（从 JWT 解析出的 sub）
     * @param issuedAtMillis JWT iat 字段（毫秒）
     * @return 已失效返回 true
     */
    public boolean isInvalidatedByUser(Long userId, Long issuedAtMillis) {
        if (userId == null || issuedAtMillis == null) {
            return false;
        }
        // 与黑名单一致：Redis 故障期间短路放行，避免每个请求都等超时
        if (degradedCache.getIfPresent(DEGRADED_KEY) != null) {
            return false;
        }
        String key = RedisKeys.TOKEN_VALID_AFTER + userId;
        try {
            String value = redis.opsForValue().get(key);
            return value != null && issuedAtMillis < Long.parseLong(value);
        } catch (Exception ex) {
            markDegraded();
            log.warn("用户令牌时间戳查询失败 userId={}，降级放行：{}", userId, ex.getMessage());
            return false;
        }
    }

    /**
     * @brief 吊销令牌
     * @param token 完整 JWT
     * @param expireAtMillis 令牌自身过期时间戳（毫秒），黑名单只需保留到此刻
     */
    public void revoke(String token, long expireAtMillis) {
        if (token == null || token.isBlank()) {
            return;
        }
        String key = redisKey(token);
        long ttlMillis = expireAtMillis - System.currentTimeMillis();
        if (ttlMillis <= 0) {
            return;
        }
        revokedCache.put(key, Boolean.TRUE);
        try {
            redis.opsForValue().set(key, "1", Duration.ofMillis(ttlMillis));
            log.info("令牌已吊销 ttl={}s", ttlMillis / 1000);
        } catch (Exception ex) {
            markDegraded();
            log.warn("令牌吊销写入 Redis 失败，仅本机生效：{}", ex.getMessage());
        }
    }

    /**
     * @brief 判断令牌是否已被吊销
     * @param token 完整 JWT
     * @return 已吊销返回 true
     */
    public boolean isRevoked(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }
        String key = redisKey(token);
        // 只信任阳性缓存：已吊销的令牌可以放心缓存，未吊销的必须每次问 Redis
        if (Boolean.TRUE.equals(revokedCache.getIfPresent(key))) {
            return true;
        }
        if (degradedCache.getIfPresent(DEGRADED_KEY) != null) {
            return false;
        }
        try {
            boolean revoked = Boolean.TRUE.equals(redis.hasKey(key));
            if (revoked) {
                revokedCache.put(key, Boolean.TRUE);
            }
            return revoked;
        } catch (Exception ex) {
            markDegraded();
            log.warn("黑名单查询 Redis 失败，降级 {} 秒内按未吊销放行：{}", DEGRADED_TTL_SECONDS, ex.getMessage());
            return false;
        }
    }

    /**
     * @brief 标记 Redis 不可用，短路一段时间
     */
    private void markDegraded() {
        degradedCache.put(DEGRADED_KEY, Boolean.TRUE);
    }

    /**
     * @brief 令牌摘要作为 Redis 键
     * @param token 完整 JWT
     * @return 完整键名
     */
    private String redisKey(String token) {
        return RedisKeys.TOKEN_BLACKLIST + sha256(token);
    }

    /**
     * @brief 计算 SHA-256 十六进制摘要
     * @param raw 原文
     * @return 64 位小写十六进制
     */
    static String sha256(String raw) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 不可用", ex);
        }
    }
}
