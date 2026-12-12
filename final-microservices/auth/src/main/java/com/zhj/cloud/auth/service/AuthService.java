package com.zhj.cloud.auth.service;

import com.zhj.cloud.auth.dto.ChangePasswordRequest;
import com.zhj.cloud.auth.dto.LoginRequest;
import com.zhj.cloud.auth.dto.LoginResponse;
import com.zhj.cloud.auth.dto.RegisterRequest;
import com.zhj.cloud.auth.dto.UserInfoResponse;

/**
 * @brief 认证服务接口
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public interface AuthService {

    /**
     * @brief 登录
     * @param request 登录请求
     * @param ip 客户端 IP
     * @param userAgent 客户端 UA
     * @return 令牌与用户信息
     */
    LoginResponse login(LoginRequest request, String ip, String userAgent);

    /**
     * @brief 注册（固定授予 USER 角色）
     * @param request 注册请求
     * @return 令牌与用户信息（注册即登录）
     */
    LoginResponse register(RegisterRequest request);

    /**
     * @brief 当前登录用户信息
     * @return 用户信息
     */
    UserInfoResponse currentUser();

    /**
     * @brief 修改密码，成功后吊销当前令牌
     * @param request 修改密码请求
     * @param rawToken 当前请求携带的原始令牌
     */
    void changePassword(ChangePasswordRequest request, String rawToken);

    /**
     * @brief 退出登录，吊销当前令牌
     * @param rawToken 当前请求携带的原始令牌
     */
    void logout(String rawToken);
}
