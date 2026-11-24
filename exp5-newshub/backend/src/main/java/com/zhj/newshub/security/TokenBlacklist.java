package com.zhj.newshub.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * 注销令牌黑名单。
 *
 * <p>JWT 本身无状态，注销必须由服务端记住“已作废”的令牌；
 * 这里用 Caffeine 存到令牌自然过期为止。单机够用，多实例部署时应换成 Redis。
 */
@Component
public class TokenBlacklist {

    private final Cache<String, Long> blacklist = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofHours(3))
            .maximumSize(100_000)
            .build();

    public void add(String token, long ttlSeconds) {
        long expireAt = System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(Math.max(1, ttlSeconds));
        blacklist.put(token, expireAt);
    }

    public boolean contains(String token) {
        Long expireAt = blacklist.getIfPresent(token);
        if (expireAt == null) {
            return false;
        }
        if (expireAt < System.currentTimeMillis()) {
            blacklist.invalidate(token);
            return false;
        }
        return true;
    }
}
