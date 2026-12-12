package com.zhj.cloud.user.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhj.cloud.common.exception.BizException;
import com.zhj.cloud.common.result.PageResult;
import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.common.result.ResultCode;
import com.zhj.cloud.common.config.SecurityProperties;
import com.zhj.cloud.common.security.LoginUser;
import com.zhj.cloud.common.security.TokenBlacklist;
import com.zhj.cloud.common.security.UserContext;
import com.zhj.cloud.user.client.WalletClient;
import com.zhj.cloud.user.dto.AdminUserResponse;
import com.zhj.cloud.user.dto.AuditLogQuery;
import com.zhj.cloud.user.dto.AuditLogResponse;
import com.zhj.cloud.user.dto.LoginLogResponse;
import com.zhj.cloud.user.dto.PermissionResponse;
import com.zhj.cloud.user.dto.RoleResponse;
import com.zhj.cloud.user.dto.UserBalance;
import com.zhj.cloud.user.dto.UserQuery;
import com.zhj.cloud.user.dto.UserRoleCode;
import com.zhj.cloud.user.entity.AuditLog;
import com.zhj.cloud.user.entity.LoginLog;
import com.zhj.cloud.user.entity.SysPermission;
import com.zhj.cloud.user.entity.SysRole;
import com.zhj.cloud.user.entity.SysRolePermission;
import com.zhj.cloud.user.entity.SysUser;
import com.zhj.cloud.user.mapper.AuditLogMapper;
import com.zhj.cloud.user.mapper.LoginLogMapper;
import com.zhj.cloud.user.mapper.SysPermissionMapper;
import com.zhj.cloud.user.mapper.SysRoleMapper;
import com.zhj.cloud.user.mapper.SysRolePermissionMapper;
import com.zhj.cloud.user.mapper.SysUserMapper;
import com.zhj.cloud.user.mapper.SysUserRoleMapper;
import com.zhj.cloud.user.entity.SysUserRole;
import com.zhj.cloud.user.service.AdminService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * @brief 管理端服务实现
 *
 * 设计要点：
 * <ul>
 *   <li>用户列表用"一次分页 + 一次批量查角色"避免 N+1；</li>
 *   <li>禁用账号禁止操作自己，防止管理员把自己锁死；</li>
 *   <li>重置密码返回一次性明文，库里只存 BCrypt 密文；</li>
 *   <li>权限分配采用"先删后插"全量覆盖，语义简单、不易遗漏。</li>
 * </ul>
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminServiceImpl implements AdminService {

    private static final SecureRandom RANDOM = new SecureRandom();

    /** @brief SUPER_ADMIN 角色码（种子中 id=1 的角色） */
    private static final String ROLE_SUPER_ADMIN = "SUPER_ADMIN";

    /** @brief ADMIN 角色码 */
    private static final String ROLE_ADMIN = "ADMIN";

    /**
     * @brief 返回角色级别：数字越大权限越高（SUPER_ADMIN=2 > ADMIN=1 > 其他=0）
     * @param roleCode 角色码
     * @return 级别
     */
    private static int roleLevelOf(String roleCode) {
        if (ROLE_SUPER_ADMIN.equals(roleCode)) return 2;
        if (ROLE_ADMIN.equals(roleCode)) return 1;
        return 0;
    }

    /**
     * @brief 查询用户的最高角色级别
     * @param userId 用户 id
     * @return 最高角色级别
     */
    private int userRoleLevel(Long userId) {
        if (userId == null) return 0;
        return userMapper.selectRolesByUserIds(List.of(userId)).stream()
                .mapToInt(rc -> roleLevelOf(rc.getCode()))
                .max().orElse(0);
    }

    /**
     * @brief 查询调用者的最高角色级别（从 UserContext 读）
     * @return 级别
     */
    private int callerRoleLevel() {
        LoginUser current = UserContext.get();
        if (current == null || current.getUserId() == null) return 0;
        return userMapper.selectRolesByUserIds(List.of(current.getUserId())).stream()
                .mapToInt(rc -> roleLevelOf(rc.getCode()))
                .max().orElse(0);
    }

    /**
     * @brief 让指定用户此前签发的令牌全部失效（Redis 不可用时仅记日志）
     * @param userId 用户 id
     */
    private void invalidateTokens(Long userId) {
        tokenBlacklist.invalidateUser(userId, System.currentTimeMillis(),
                securityProperties.getJwt().getExpireSeconds() * 1000L);
    }

    /**
     * @brief 校验当前操作者有权管理目标账号
     *
     * 规则：普通账号（级别 0）任何具备接口权限的管理员都可以管理；
     * 管理员账号只能由<b>更高级别</b>操作，超级管理员可以管理任何人（禁用自己另有拦截）。
     * 这样 ADMIN 无法重置 SUPER_ADMIN 或其他 ADMIN 的密码来接管账号。
     * 由于禁用自己被拦截、且只有超管能操作超管，系统里至少会保留一个可用超管。
     *
     * @param targetUserId 目标用户 id
     * @throws BizException 无权操作时抛出 FORBIDDEN
     */
    private void requireManageable(Long targetUserId) {
        int target = userRoleLevel(targetUserId);
        if (target == 0) {
            return;
        }
        int caller = callerRoleLevel();
        if (caller < 2 && target >= caller) {
            throw new BizException(ResultCode.FORBIDDEN, "无权操作同级或更高级别的管理员账号");
        }
    }

    /** @brief 重置密码字符集：去掉易混淆的 0/O/1/l/I */
    private static final String PASSWORD_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysRolePermissionMapper rolePermissionMapper;
    private final SysPermissionMapper permissionMapper;
    private final AuditLogMapper auditLogMapper;
    private final LoginLogMapper loginLogMapper;
    private final PasswordEncoder passwordEncoder;
    private final WalletClient walletClient;
    private final TokenBlacklist tokenBlacklist;
    private final SysUserRoleMapper userRoleMapper;
    private final SecurityProperties securityProperties;

    @Override
    public PageResult<AdminUserResponse> pageUsers(UserQuery query) {
        int pageNo = query.getPage() == null || query.getPage() < 1 ? 1 : query.getPage();
        int pageSize = query.getSize() == null || query.getSize() < 1 ? 10 : Math.min(query.getSize(), 50);

        var wrapper = Wrappers.<SysUser>lambdaQuery();
        String keyword = query.getKeyword();
        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(w -> w.like(SysUser::getUsername, keyword)
                    .or().like(SysUser::getNickname, keyword)
                    .or().like(SysUser::getPhone, keyword));
        }
        if (query.getStatus() != null) {
            wrapper.eq(SysUser::getStatus, query.getStatus());
        }
        wrapper.orderByDesc(SysUser::getCreateTime);

        Page<SysUser> result = userMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        List<SysUser> users = result.getRecords();

        Map<Long, List<String>> roleMap = Map.of();
        Map<Long, BigDecimal> balanceMap = Map.of();
        if (!users.isEmpty()) {
            List<Long> ids = users.stream().map(SysUser::getId).toList();
            roleMap = userMapper.selectRolesByUserIds(ids).stream()
                    .collect(Collectors.groupingBy(UserRoleCode::getUserId,
                            Collectors.mapping(UserRoleCode::getCode, Collectors.toList())));
            balanceMap = loadBalances(ids);
        }
        final Map<Long, List<String>> finalRoleMap = roleMap;
        final Map<Long, BigDecimal> finalBalanceMap = balanceMap;
        List<AdminUserResponse> records = users.stream()
                .map(user -> {
                    AdminUserResponse response = AdminUserResponse.of(user,
                            finalRoleMap.getOrDefault(user.getId(), List.of()));
                    // 余额已迁移到 wallet_db，这里用 Feign 批量补齐；wallet 不可用时显示 0
                    response.setBalance(finalBalanceMap.getOrDefault(user.getId(), BigDecimal.ZERO));
                    return response;
                })
                .toList();
        return PageResult.of(records, result.getTotal(), pageNo, pageSize);
    }

    /**
     * @brief 批量查询余额（失败降级为空 Map）
     * @param ids 用户 id 列表
     * @return 用户 id → 余额
     */
    private Map<Long, BigDecimal> loadBalances(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Map.of();
        }
        try {
            String joined = ids.stream().map(String::valueOf).collect(Collectors.joining(","));
            Result<List<UserBalance>> result = walletClient.batch(joined);
            if (result != null && result.isSuccess() && result.getData() != null) {
                return result.getData().stream()
                        .collect(Collectors.toMap(UserBalance::getUserId, UserBalance::getBalance, (a, b) -> a));
            }
        } catch (Exception ex) {
            log.warn("查询钱包余额失败，管理端余额降级为 0：{}", ex.getMessage());
        }
        return Map.of();
    }

    @Override
    public void changeUserStatus(Long userId, Integer status) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ResultCode.NOT_FOUND, "用户不存在");
        }
        LoginUser current = UserContext.get();
        if (current != null && current.getUserId() != null && current.getUserId().equals(userId)) {
            throw new BizException(ResultCode.BUSINESS_ERROR, "不能禁用自己的账号");
        }
        requireManageable(userId);
        user.setStatus(status);
        userMapper.updateById(user);
        if (status != null && status != 1) {
            // 禁用后该用户已签发的令牌全部作废，否则在令牌过期前仍可继续操作
            invalidateTokens(userId);
        }
        log.info("用户状态变更 userId={} status={} operator={}", userId, status,
                current == null ? null : current.getUsername());
    }

    @Override
    public String resetPassword(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ResultCode.NOT_FOUND, "用户不存在");
        }
        requireManageable(userId);
        String plain = randomPassword(10);
        user.setPassword(passwordEncoder.encode(plain));
        userMapper.updateById(user);
        // 重置密码通常意味着账号可能被盗用，旧令牌必须立即失效
        invalidateTokens(userId);
        log.info("管理员重置密码 userId={} username={}", userId, user.getUsername());
        return plain;
    }

    @Override
    public List<RoleResponse> listRoles() {
        List<SysRole> roles = roleMapper.selectList(null);
        List<SysRolePermission> relations = rolePermissionMapper.selectList(null);
        Map<Long, List<Long>> permissionMap = relations.stream()
                .collect(Collectors.groupingBy(SysRolePermission::getRoleId,
                        Collectors.mapping(SysRolePermission::getPermissionId, Collectors.toList())));
        return roles.stream()
                .map(role -> RoleResponse.builder()
                        .id(role.getId())
                        .code(role.getCode())
                        .name(role.getName())
                        .description(role.getDescription())
                        .permissionIds(permissionMap.getOrDefault(role.getId(), List.of()))
                        .build())
                .toList();
    }

    @Override
    public List<PermissionResponse> listPermissions() {
        return permissionMapper.selectList(Wrappers.<SysPermission>lambdaQuery()
                        .orderByAsc(SysPermission::getSort))
                .stream()
                .map(PermissionResponse::of)
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateRolePermissions(Long roleId, List<Long> permissionIds) {
        SysRole role = roleMapper.selectById(roleId);
        if (role == null) {
            throw new BizException(ResultCode.NOT_FOUND, "角色不存在");
        }
        if (ROLE_SUPER_ADMIN.equals(role.getCode())) {
            throw new BizException(ResultCode.FORBIDDEN, "超级管理员角色的权限不可修改");
        }
        // 验证权限 id 均存在，过滤掉不存在的 id，防止垃圾数据写入
        List<Long> validIds = List.of();
        if (permissionIds != null && !permissionIds.isEmpty()) {
            List<Long> nonNull = permissionIds.stream().filter(id -> id != null).toList();
            if (!nonNull.isEmpty()) {
                Set<Long> existing = permissionMapper.selectBatchIds(nonNull).stream()
                        .map(SysPermission::getId).collect(Collectors.toSet());
                validIds = nonNull.stream().filter(existing::contains).toList();
                if (validIds.size() < nonNull.size()) {
                    log.warn("updateRolePermissions: {} 个权限 id 不存在，已忽略",
                            nonNull.size() - validIds.size());
                }
            }
        }
        rolePermissionMapper.delete(Wrappers.<SysRolePermission>lambdaQuery()
                .eq(SysRolePermission::getRoleId, roleId));
        for (Long permissionId : validIds) {
            SysRolePermission relation = new SysRolePermission();
            relation.setRoleId(roleId);
            relation.setPermissionId(permissionId);
            rolePermissionMapper.insert(relation);
        }
        // 权限码写在令牌里：不让旧令牌失效的话，被收回的权限在令牌过期前仍然可用
        userRoleMapper.selectList(Wrappers.<SysUserRole>lambdaQuery().eq(SysUserRole::getRoleId, roleId))
                .forEach(relation -> invalidateTokens(relation.getUserId()));
        log.info("角色权限更新 roleId={} count={}", roleId,
                permissionIds == null ? 0 : permissionIds.size());
    }

    @Override
    public PageResult<AuditLogResponse> pageAuditLogs(AuditLogQuery query) {
        int pageNo = query.getPage() == null || query.getPage() < 1 ? 1 : query.getPage();
        int pageSize = query.getSize() == null || query.getSize() < 1 ? 10 : Math.min(query.getSize(), 50);

        var wrapper = Wrappers.<AuditLog>lambdaQuery();
        if (query.getModule() != null && !query.getModule().isBlank()) {
            wrapper.eq(AuditLog::getModule, query.getModule());
        }
        if (query.getUsername() != null && !query.getUsername().isBlank()) {
            wrapper.eq(AuditLog::getUsername, query.getUsername());
        }
        if (query.getStartDate() != null) {
            wrapper.ge(AuditLog::getCreateTime, query.getStartDate().atStartOfDay());
        }
        if (query.getEndDate() != null) {
            wrapper.lt(AuditLog::getCreateTime, query.getEndDate().plusDays(1).atStartOfDay());
        }
        wrapper.orderByDesc(AuditLog::getCreateTime);

        Page<AuditLog> result = auditLogMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        List<AuditLogResponse> records = result.getRecords().stream()
                .map(AuditLogResponse::of)
                .toList();
        return PageResult.of(records, result.getTotal(), pageNo, pageSize);
    }

    @Override
    public PageResult<LoginLogResponse> pageLoginLogs(String username, int page, int size) {
        int pageNo = Math.max(page, 1);
        int pageSize = size < 1 ? 10 : Math.min(size, 50);

        var wrapper = Wrappers.<LoginLog>lambdaQuery();
        if (username != null && !username.isBlank()) {
            wrapper.eq(LoginLog::getUsername, username);
        }
        wrapper.orderByDesc(LoginLog::getCreateTime);

        Page<LoginLog> result = loginLogMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        List<LoginLogResponse> records = result.getRecords().stream()
                .map(LoginLogResponse::of)
                .toList();
        return PageResult.of(records, result.getTotal(), pageNo, pageSize);
    }

    /**
     * @brief 生成随机密码
     * @param length 长度
     * @return 明文密码
     */
    private String randomPassword(int length) {
        StringBuilder builder = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            builder.append(PASSWORD_CHARS.charAt(RANDOM.nextInt(PASSWORD_CHARS.length())));
        }
        return builder.toString();
    }
}
