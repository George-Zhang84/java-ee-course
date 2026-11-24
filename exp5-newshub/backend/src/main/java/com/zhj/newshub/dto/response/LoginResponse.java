package com.zhj.newshub.dto.response;

import lombok.Data;

/**
 * 登录响应：令牌 + 用户信息，前端存 Pinia/localStorage。
 */
@Data
public class LoginResponse {

    private String token;
    private long expiresIn;
    private UserInfoVO user;
}
