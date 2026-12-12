package com.zhj.cloud.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * @brief 登录请求
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
public class LoginRequest {

    /** @brief 登录名 */
    @NotBlank(message = "用户名不能为空")
    private String username;

    /** @brief 明文密码（仅传输层出现，落库永远只有 BCrypt 密文） */
    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 32, message = "密码长度需在 6~32 位之间")
    private String password;
}
