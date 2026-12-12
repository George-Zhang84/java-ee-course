package com.zhj.cloud.auth.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.zhj.cloud.auth.dto.ChangePasswordRequest;
import com.zhj.cloud.auth.dto.LoginRequest;
import com.zhj.cloud.auth.dto.LoginResponse;
import com.zhj.cloud.auth.dto.RegisterRequest;
import com.zhj.cloud.auth.dto.UserInfoResponse;
import com.zhj.cloud.auth.entity.LoginLog;
import com.zhj.cloud.auth.entity.SysRole;
import com.zhj.cloud.auth.entity.SysUser;
import com.zhj.cloud.auth.entity.SysUserRole;
import com.zhj.cloud.auth.mapper.LoginLogMapper;
import com.zhj.cloud.auth.mapper.SysRoleMapper;
import com.zhj.cloud.auth.mapper.SysUserMapper;
import com.zhj.cloud.auth.mapper.SysUserRoleMapper;
import com.zhj.cloud.auth.service.AuthService;
import com.zhj.cloud.auth.support.LoginAttemptGuard;
import com.zhj.cloud.common.config.SecurityProperties;
import com.zhj.cloud.common.exception.BizException;
import com.zhj.cloud.common.result.ResultCode;
import com.zhj.cloud.common.security.JwtUtils;
import com.zhj.cloud.common.security.LoginUser;
import com.zhj.cloud.common.security.TokenBlacklist;
import com.zhj.cloud.common.security.UserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * @brief 认证服务实现
 *
 * 登录流程的安全设计（与实验四一脉相承）：
 * <ol>
 *   <li><b>失败计数</b>：Redis 原子计数，5 分钟 5 次即锁定，且先判锁定再算 BCrypt，省 CPU；</li>
 *   <li><b>统一错误提示</b>：用户不存在与密码错误返回同一句话，防账号枚举；</li>
 *   <li><b>BCrypt 校验</b>：库中只有密文，逐次加盐比对；</li>
 *   <li><b>禁用拦截</b>：status=0 即使密码正确也不签发令牌；</li>
 *   <li><b>令牌可吊销</b>：退出/改密写入 Redis 黑名单，网关每个请求校验。</li>
 * </ol>
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    /** @brief 注册时固定授予的角色（不接受前端传参） */
    private static final String DEFAULT_ROLE = "USER";

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final LoginLogMapper loginLogMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;
    private final TokenBlacklist tokenBlacklist;
    private final LoginAttemptGuard loginAttemptGuard;
    private final SecurityProperties securityProperties;

    @Override
    public LoginResponse login(LoginRequest request, String ip, String userAgent) {
        String username = request.getUsername().trim();
        if (loginAttemptGuard.isBlocked(username)) {
            throw new BizException(ResultCode.TOO_MANY_REQUESTS,
                    "登录失败次数过多，请 " + LoginAttemptGuard.WINDOW.toMinutes() + " 分钟后再试");
        }

        SysUser user = userMapper.selectOne(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getUsername, username));

        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            loginAttemptGuard.recordFailure(username);
            recordLoginLog(user == null ? null : user.getId(), username, ip, userAgent, false, "用户名或密码错误");
            throw new BizException(ResultCode.UNAUTHORIZED, "用户名或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            recordLoginLog(user.getId(), username, ip, userAgent, false, "账号已被禁用");
            throw new BizException(ResultCode.FORBIDDEN, "账号已被禁用，请联系管理员");
        }

        loginAttemptGuard.reset(username);
        recordLoginLog(user.getId(), username, ip, userAgent, true, "登录成功");
        return buildLoginResponse(user);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public LoginResponse register(RegisterRequest request) {
        String username = request.getUsername().trim();
        Long exists = userMapper.selectCount(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getUsername, username));
        if (exists != null && exists > 0) {
            throw new BizException(ResultCode.BUSINESS_ERROR, "用户名已被占用");
        }

        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setNickname(request.getNickname());
        user.setPhone(request.getPhone());
        user.setEmail(request.getEmail());
        user.setBalance(BigDecimal.ZERO);
        user.setCreditScore(100);
        user.setStatus(1);
        user.setDeleted(0);
        userMapper.insert(user);

        SysRole role = roleMapper.selectOne(Wrappers.<SysRole>lambdaQuery()
                .eq(SysRole::getCode, DEFAULT_ROLE));
        if (role == null) {
            throw new BizException(ResultCode.SYSTEM_ERROR, "系统角色数据缺失，请联系管理员");
        }
        SysUserRole relation = new SysUserRole();
        relation.setUserId(user.getId());
        relation.setRoleId(role.getId());
        userRoleMapper.insert(relation);

        log.info("新用户注册成功 username={} userId={}", username, user.getId());
        // 回查一次以拿到库中默认值（createTime、balance 等）
        SysUser saved = userMapper.selectById(user.getId());
        return buildLoginResponse(saved == null ? user : saved);
    }

    @Override
    public UserInfoResponse currentUser() {
        Long userId = UserContext.userId();
        if (userId == null) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        UserInfoResponse response = UserInfoResponse.of(user);
        LoginUser loginUser = UserContext.get();
        if (loginUser != null) {
            response.setRoles(loginUser.getRoles());
            response.setPermissions(loginUser.getPermissions());
        }
        return response;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changePassword(ChangePasswordRequest request, String rawToken) {
        Long userId = UserContext.userId();
        if (userId == null) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            throw new BizException(ResultCode.BUSINESS_ERROR, "原密码不正确");
        }
        if (request.getOldPassword().equals(request.getNewPassword())) {
            throw new BizException(ResultCode.BUSINESS_ERROR, "新密码不能与原密码相同");
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userMapper.updateById(user);

        // 改密后当前令牌与该用户在其他设备上的令牌全部失效，强制重新登录
        revoke(rawToken);
        tokenBlacklist.invalidateUser(userId, System.currentTimeMillis(),
                securityProperties.getJwt().getExpireSeconds() * 1000L);
        log.info("用户 {} 修改密码成功，全部旧令牌已吊销", user.getUsername());
    }

    @Override
    public void logout(String rawToken) {
        revoke(rawToken);
    }

    /**
     * @brief 组装登录响应（签发令牌 + 角色权限）
     * @param user 用户实体
     * @return 登录响应
     */
    private LoginResponse buildLoginResponse(SysUser user) {
        Set<String> roles = new LinkedHashSet<>(userMapper.selectRoleCodes(user.getId()));
        Set<String> permissions = new LinkedHashSet<>(userMapper.selectPermissionCodes(user.getId()));

        LoginUser loginUser = LoginUser.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .roles(roles)
                .permissions(permissions)
                .build();
        String token = jwtUtils.issue(loginUser);

        UserInfoResponse userInfo = UserInfoResponse.of(user);
        userInfo.setRoles(roles);
        userInfo.setPermissions(permissions);

        return LoginResponse.builder()
                .token(token)
                .tokenType("Bearer")
                .expiresIn(jwtUtils.getExpireSeconds())
                .user(userInfo)
                .roles(roles)
                .permissions(permissions)
                .build();
    }

    /**
     * @brief 记录登录日志（失败也不影响主流程）
     * @param userId 用户 id，可为 null
     * @param username 登录名
     * @param ip 客户端 IP
     * @param userAgent 客户端 UA
     * @param success 是否成功
     * @param message 说明
     */
    private void recordLoginLog(Long userId, String username, String ip, String userAgent,
                                boolean success, String message) {
        try {
            LoginLog entity = new LoginLog();
            entity.setUserId(userId);
            entity.setUsername(username);
            entity.setIp(ip);
            entity.setUserAgent(userAgent != null && userAgent.length() > 255
                    ? userAgent.substring(0, 255) : userAgent);
            entity.setSuccess(success ? 1 : 0);
            entity.setMsg(message);
            loginLogMapper.insert(entity);
        } catch (Exception ex) {
            log.warn("登录日志写入失败：{}", ex.getMessage());
        }
    }

    /**
     * @brief 吊销令牌（尽力而为）
     * @param rawToken 原始令牌
     */
    private void revoke(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        // 黑名单只需保留到令牌自身过期：优先取令牌里的 exp，解析失败（已过期 / 伪造）则无需吊销
        LoginUser parsed = jwtUtils.parseQuietly(rawToken);
        if (parsed == null) {
            return;
        }
        long expireAt = parsed.getExpireAt() != null ? parsed.getExpireAt()
                : System.currentTimeMillis() + securityProperties.getJwt().getExpireSeconds() * 1000L;
        tokenBlacklist.revoke(rawToken, expireAt);
    }
}
