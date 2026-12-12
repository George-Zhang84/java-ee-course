package com.zhj.cloud.auth.controller;

import com.zhj.cloud.auth.dto.ChangePasswordRequest;
import com.zhj.cloud.auth.dto.LoginRequest;
import com.zhj.cloud.auth.dto.LoginResponse;
import com.zhj.cloud.auth.dto.RegisterRequest;
import com.zhj.cloud.auth.dto.UserInfoResponse;
import com.zhj.cloud.auth.service.AuthService;
import com.zhj.cloud.common.result.Result;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * @brief 认证接口
 *
 * 路径与实验四完全一致（{@code /api/auth/**}），前端无需调整。
 * 网关负责 JWT 校验，这里只处理业务：登录、注册、当前用户、改密、退出。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /**
     * @brief 登录
     * @param request 登录请求
     * @param httpRequest 原始请求（取 IP 与 UA 写登录日志）
     * @return 令牌与用户信息
     */
    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request,
                                       HttpServletRequest httpRequest) {
        String ip = clientIp(httpRequest);
        String userAgent = httpRequest.getHeader(HttpHeaders.USER_AGENT);
        return Result.ok(authService.login(request, ip, userAgent));
    }

    /**
     * @brief 注册（默认 USER 角色，注册成功即登录）
     * @param request 注册请求
     * @return 令牌与用户信息
     */
    @PostMapping("/register")
    public Result<LoginResponse> register(@Valid @RequestBody RegisterRequest request) {
        return Result.ok(authService.register(request));
    }

    /**
     * @brief 当前登录用户
     * @return 用户信息 + 角色 + 权限码
     */
    @GetMapping("/me")
    public Result<UserInfoResponse> me() {
        return Result.ok(authService.currentUser());
    }

    /**
     * @brief 修改密码（成功后当前令牌失效）
     * @param request 修改密码请求
     * @param authorization 认证头
     * @return 空响应
     */
    @PutMapping("/password")
    public Result<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request,
                                       @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false)
                                       String authorization) {
        authService.changePassword(request, extractToken(authorization));
        return Result.ok();
    }

    /**
     * @brief 退出登录（令牌加入黑名单）
     * @param authorization 认证头
     * @return 空响应
     */
    @PostMapping("/logout")
    public Result<Void> logout(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false)
                               String authorization) {
        authService.logout(extractToken(authorization));
        return Result.ok();
    }

    /**
     * @brief 从认证头中提取令牌
     * @param authorization Authorization 头
     * @return 令牌，缺失返回 null
     */
    private String extractToken(String authorization) {
        if (authorization == null || authorization.isBlank()) {
            return null;
        }
        return authorization.startsWith("Bearer ")
                ? authorization.substring(7).trim()
                : authorization.trim();
    }

    /**
     * @brief 解析客户端真实 IP
     *
     * 网关转发后会带 {@code X-Client-IP}（网关识别的真实 IP）；直连本服务时用对端地址。
     * 不读 {@code X-Forwarded-For}：它的第一个值完全由客户端控制，登录日志里会出现伪造 IP。
     *
     * @param request 请求
     * @return 客户端 IP
     */
    private String clientIp(HttpServletRequest request) {
        // 只信任网关注入的头（网关会先剥掉客户端自带的同名头）
        String ip = request.getHeader(com.zhj.cloud.common.constant.SecurityHeaders.CLIENT_IP);
        return ip == null || ip.isBlank() ? request.getRemoteAddr() : ip.trim();
    }
}
