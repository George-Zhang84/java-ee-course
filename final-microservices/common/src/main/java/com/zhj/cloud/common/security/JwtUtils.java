package com.zhj.cloud.common.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * @brief JWT 签发与校验工具
 *
 * 令牌只由 auth 服务签发、由网关校验，其它服务不接触 JWT，只信任网关注入的身份头。
 * 这样"认证"在整个系统里只发生一次，服务数量增加也不会放大校验开销。
 *
 * <p>载荷约定：{@code sub}=用户 id，另含 username / roles / permissions 三个自定义声明。
 * 权限码直接写进令牌，换来的是网关零查库；代价是权限变更后需要重新登录（报告第 8 节会说明）。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public class JwtUtils {

    private static final Logger log = LoggerFactory.getLogger(JwtUtils.class);

    /** @brief HS256 要求密钥不少于 32 字节 */
    private static final int MIN_SECRET_BYTES = 32;

    private static final String CLAIM_USERNAME = "username";
    private static final String CLAIM_ROLES = "roles";
    private static final String CLAIM_PERMISSIONS = "permissions";

    private final SecretKey key;
    private final long expireSeconds;

    /**
     * @brief 构造工具实例
     * @param secret 签名密钥，长度不足 32 字节会直接启动失败（尽早暴露配置错误）
     * @param expireSeconds 令牌有效期（秒）
     */
    public JwtUtils(String secret, long expireSeconds) {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT 密钥长度必须不少于 " + MIN_SECRET_BYTES + " 字节");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expireSeconds = expireSeconds;
    }

    /**
     * @brief 为用户签发令牌
     * @param user 登录用户（含角色与权限码）
     * @return 紧凑格式的 JWT 字符串
     */
    public String issue(LoginUser user) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .subject(String.valueOf(user.getUserId()))
                .claim(CLAIM_USERNAME, user.getUsername())
                .claim(CLAIM_ROLES, new ArrayList<>(user.getRoles()))
                .claim(CLAIM_PERMISSIONS, new ArrayList<>(user.getPermissions()))
                .issuedAt(new Date(now))
                .expiration(new Date(now + expireSeconds * 1000L))
                .signWith(key)
                .compact();
    }

    /**
     * @brief 校验并解析令牌
     * @param token 紧凑格式的 JWT
     * @return 解析出的用户
     * @throws JwtException 令牌过期、签名不匹配或被篡改时抛出
     */
    public LoginUser parse(String token) throws JwtException {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        LoginUser user = new LoginUser();
        user.setUserId(Long.valueOf(claims.getSubject()));
        user.setUsername(claims.get(CLAIM_USERNAME, String.class));
        user.setRoles(readStringSet(claims.get(CLAIM_ROLES)));
        user.setPermissions(readStringSet(claims.get(CLAIM_PERMISSIONS)));
        Date issuedAt = claims.getIssuedAt();
        user.setIssuedAt(issuedAt == null ? null : issuedAt.getTime());
        Date expiration = claims.getExpiration();
        user.setExpireAt(expiration == null ? null : expiration.getTime());
        return user;
    }

    /**
     * @brief 解析令牌，失败时返回 null 而不抛异常
     *
     * 用于"公开接口带了过期令牌"的场景：不应因为令牌过期就把游客挡在门外。
     *
     * @param token 紧凑格式的 JWT
     * @return 解析成功返回用户，失败返回 null
     */
    public LoginUser parseQuietly(String token) {
        try {
            return parse(token);
        } catch (JwtException | IllegalArgumentException ex) {
            log.debug("令牌解析失败：{}", ex.getMessage());
            return null;
        }
    }

    /**
     * @brief 令牌有效期（秒）
     * @return 有效期
     */
    public long getExpireSeconds() {
        return expireSeconds;
    }

    /**
     * @brief 把声明值安全地转成字符串集合
     * @param raw JWT 声明中的原始值
     * @return 非 null 的集合
     */
    private Set<String> readStringSet(Object raw) {
        Set<String> result = new LinkedHashSet<>();
        if (raw instanceof List<?> list) {
            for (Object item : list) {
                if (item != null) {
                    result.add(String.valueOf(item));
                }
            }
        }
        return result;
    }
}
