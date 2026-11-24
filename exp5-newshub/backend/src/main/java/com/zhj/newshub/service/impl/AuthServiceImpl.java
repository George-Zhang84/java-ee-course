package com.zhj.newshub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.zhj.newshub.common.BizException;
import com.zhj.newshub.common.ResultCode;
import com.zhj.newshub.dto.request.LoginRequest;
import com.zhj.newshub.dto.request.RegisterRequest;
import com.zhj.newshub.dto.response.LoginResponse;
import com.zhj.newshub.dto.response.UserInfoVO;
import com.zhj.newshub.entity.SysUser;
import com.zhj.newshub.mapper.SysUserMapper;
import com.zhj.newshub.security.JwtUtil;
import com.zhj.newshub.security.LoginUser;
import com.zhj.newshub.security.TokenBlacklist;
import com.zhj.newshub.service.AuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 认证服务。
 *
 * <p>安全要点：BCrypt 存储密码；登录失败 5 次/5 分钟限流；错误提示统一为
 * “用户名或密码错误”避免枚举；JWT 注销进黑名单。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final int MAX_FAILURES = 5;

    private final SysUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final TokenBlacklist tokenBlacklist;

    private final Cache<String, AtomicInteger> failureCounter = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofMinutes(5))
            .maximumSize(10_000)
            .build();

    @Override
    public LoginResponse login(LoginRequest request, String ip) {
        String username = request.getUsername().trim();
        String key = ip + ":" + username.toLowerCase(Locale.ROOT);
        AtomicInteger failures = failureCounter.get(key, k -> new AtomicInteger());
        if (failures.get() >= MAX_FAILURES) {
            throw new BizException(ResultCode.TOO_MANY_REQUESTS, "登录失败次数过多，请 5 分钟后再试");
        }

        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, username)
                .last("LIMIT 1"));
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            failures.incrementAndGet();
            throw new BizException(ResultCode.BIZ_ERROR, "用户名或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BizException(ResultCode.USER_DISABLED);
        }
        failureCounter.invalidate(key);

        user.setLastLoginTime(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
        log.info("用户登录成功 username={} ip={}", username, ip);
        return buildLoginResponse(user);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public LoginResponse register(RegisterRequest request, String ip) {
        String username = request.getUsername().trim();
        Long exists = userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, username));
        if (exists != null && exists > 0) {
            throw new BizException(ResultCode.REPEAT_SUBMIT, "用户名已被占用");
        }
        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setNickname(request.getNickname() == null || request.getNickname().isBlank()
                ? username : request.getNickname().trim());
        user.setEmail(request.getEmail());
        user.setRole("USER");
        user.setStatus(1);
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.insert(user);
        log.info("用户注册成功 username={} ip={}", username, ip);
        return buildLoginResponse(user);
    }

    @Override
    public void logout(String token) {
        if (token != null && !token.isBlank()) {
            tokenBlacklist.add(token, jwtUtil.getExpireSeconds());
        }
    }

    @Override
    public UserInfoVO me(LoginUser loginUser) {
        SysUser user = userMapper.selectById(loginUser.getId());
        if (user == null || user.getStatus() == null || user.getStatus() != 1) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        return toInfo(user);
    }

    private LoginResponse buildLoginResponse(SysUser user) {
        LoginResponse response = new LoginResponse();
        response.setToken(jwtUtil.generate(user));
        response.setExpiresIn(jwtUtil.getExpireSeconds());
        response.setUser(toInfo(user));
        return response;
    }

    private UserInfoVO toInfo(SysUser user) {
        UserInfoVO vo = new UserInfoVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setEmail(user.getEmail());
        vo.setRole(user.getRole());
        vo.setStatus(user.getStatus());
        return vo;
    }
}
