package com.zhj.cloud.common.config;

import com.zhj.cloud.common.security.TokenBlacklist;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * @brief Redis 公共能力自动装配
 *
 * 只有 classpath 中存在 Redis 客户端时才生效；未引入 Redis 的服务不会受影响。
 * 当前提供令牌黑名单，B7 会在此基础上增加幂等键。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@AutoConfiguration
@ConditionalOnClass(StringRedisTemplate.class)
public class CommonRedisAutoConfiguration {

    /**
     * @brief 令牌黑名单（Redis + 本地缓存）
     * @param redis 字符串模板
     * @return 黑名单实例
     */
    @Bean
    @ConditionalOnMissingBean
    public TokenBlacklist tokenBlacklist(StringRedisTemplate redis) {
        return new TokenBlacklist(redis);
    }
}
