package com.zhj.cloud.common.security;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * @brief 当前登录用户（由网关解析 JWT 后生成，下游从请求头还原）
 *
 * 与实验四的 {@code LoginUser} 语义一致，但去掉了 Spring Security 的耦合：
 * 微服务里网关只做一次认证，下游拿到的是"已完成认证"的用户快照，
 * 不再每个服务都去查库、比对密码。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginUser {

    /** @brief 用户主键 */
    private Long userId;

    /** @brief 登录名 */
    private String username;

    /** @brief 角色码集合，如 USER / SELLER / ADMIN */
    @Builder.Default
    private Set<String> roles = new LinkedHashSet<>();

    /** @brief 权限码集合，如 product:publish、order:pay */
    @Builder.Default
    private Set<String> permissions = new LinkedHashSet<>();

    /** @brief 令牌签发时间（毫秒，JWT iat 精度为秒）；仅网关解析令牌时填充，下游为 null */
    private Long issuedAt;

    /** @brief 令牌过期时间（毫秒）；仅网关 / 认证服务解析令牌时填充，下游为 null */
    private Long expireAt;

    /**
     * @brief 判断是否具备某个角色
     * @param role 角色码
     * @return 具备返回 true
     */
    public boolean hasRole(String role) {
        return role != null && roles != null && roles.contains(role);
    }

    /**
     * @brief 判断是否具备某个权限码
     * @param permission 权限码
     * @return 具备返回 true
     */
    public boolean hasPermission(String permission) {
        return permission != null && permissions != null && permissions.contains(permission);
    }

    /**
     * @brief 构造匿名用户（未登录场景的默认值）
     * @return 不含任何角色与权限的用户对象
     */
    public static LoginUser anonymous() {
        return LoginUser.builder()
                .roles(Collections.emptySet())
                .permissions(Collections.emptySet())
                .build();
    }
}
