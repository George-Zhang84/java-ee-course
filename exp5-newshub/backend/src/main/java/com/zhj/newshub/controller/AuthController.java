package com.zhj.newshub.controller;

import com.zhj.newshub.common.Result;
import com.zhj.newshub.dto.request.LoginRequest;
import com.zhj.newshub.dto.request.RegisterRequest;
import com.zhj.newshub.dto.response.LoginResponse;
import com.zhj.newshub.dto.response.UserInfoVO;
import com.zhj.newshub.security.JwtAuthenticationFilter;
import com.zhj.newshub.security.SecurityUtils;
import com.zhj.newshub.service.AuthService;
import com.zhj.newshub.util.IpUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        return Result.ok(authService.login(request, IpUtil.clientIp(http)));
    }

    @PostMapping("/register")
    public Result<LoginResponse> register(@Valid @RequestBody RegisterRequest request, HttpServletRequest http) {
        return Result.ok(authService.register(request, IpUtil.clientIp(http)));
    }

    @PostMapping("/logout")
    public Result<Void> logout(@RequestHeader(value = JwtAuthenticationFilter.HEADER, required = false) String header) {
        if (header != null && header.startsWith(JwtAuthenticationFilter.PREFIX)) {
            authService.logout(header.substring(JwtAuthenticationFilter.PREFIX.length()).trim());
        }
        return Result.ok();
    }

    @GetMapping("/me")
    public Result<UserInfoVO> me() {
        return Result.ok(authService.me(SecurityUtils.requireUser()));
    }
}
