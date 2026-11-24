package com.zhj.newshub.security;

import com.zhj.newshub.config.NewsHubProperties;
import com.zhj.newshub.entity.SysUser;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

/**
 * JWT 签发与校验（HS256）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtUtil {

    private final NewsHubProperties properties;
    private SecretKey key;

    @PostConstruct
    void init() {
        String secret = properties.getJwt().getSecret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("newshub.jwt.secret 至少需要 32 字节，请在环境变量 JWT_SECRET 中配置");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String generate(SysUser user) {
        Instant now = Instant.now();
        Instant expiry = now.plusSeconds(properties.getJwt().getExpireSeconds());
        return Jwts.builder()
                .subject(String.valueOf(user.getId()))
                .claim("username", user.getUsername())
                .claim("role", user.getRole())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .signWith(key)
                .compact();
    }

    /**
     * @return 解析成功返回登录主体；令牌无效/过期返回 null（不抛异常，交给入口点统一 401）
     */
    public LoginUser parse(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            String role = claims.get("role", String.class);
            String username = claims.get("username", String.class);
            if (role == null || username == null) {
                return null;
            }
            return new LoginUser(Long.valueOf(claims.getSubject()), username, role);
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("JWT 解析失败: {}", e.getMessage());
            return null;
        }
    }

    public long getExpireSeconds() {
        return properties.getJwt().getExpireSeconds();
    }
}
