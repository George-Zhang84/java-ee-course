package com.zhj.cloud.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;

/**
 * @brief 登录/注册响应
 *
 * 字段与实验四保持一致，前端 store 无需改动：{@code token + user + roles + permissions}。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginResponse {

    /** @brief 访问令牌 */
    private String token;

    /** @brief 固定为 Bearer */
    private String tokenType;

    /** @brief 有效期（秒） */
    private long expiresIn;

    /** @brief 用户信息 */
    private UserInfoResponse user;

    /** @brief 角色码集合 */
    private Set<String> roles;

    /** @brief 权限码集合 */
    private Set<String> permissions;
}
