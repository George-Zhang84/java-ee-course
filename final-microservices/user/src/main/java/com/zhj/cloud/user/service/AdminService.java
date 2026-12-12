package com.zhj.cloud.user.service;

import com.zhj.cloud.common.result.PageResult;
import com.zhj.cloud.user.dto.AdminUserResponse;
import com.zhj.cloud.user.dto.AuditLogQuery;
import com.zhj.cloud.user.dto.AuditLogResponse;
import com.zhj.cloud.user.dto.LoginLogResponse;
import com.zhj.cloud.user.dto.PermissionResponse;
import com.zhj.cloud.user.dto.RoleResponse;
import com.zhj.cloud.user.dto.UserQuery;

import java.util.List;

/**
 * @brief 管理端服务：用户、角色权限、日志查询
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public interface AdminService {

    /**
     * @brief 用户分页
     * @param query 查询条件
     * @return 分页结果
     */
    PageResult<AdminUserResponse> pageUsers(UserQuery query);

    /**
     * @brief 启用/禁用用户
     * @param userId 用户 id
     * @param status 1 启用 0 禁用
     */
    void changeUserStatus(Long userId, Integer status);

    /**
     * @brief 重置密码
     * @param userId 用户 id
     * @return 一次性明文密码
     */
    String resetPassword(Long userId);

    /**
     * @brief 角色列表（含已分配权限 id）
     * @return 角色列表
     */
    List<RoleResponse> listRoles();

    /**
     * @brief 全量权限清单
     * @return 权限列表
     */
    List<PermissionResponse> listPermissions();

    /**
     * @brief 重新分配角色权限（全量覆盖）
     * @param roleId 角色 id
     * @param permissionIds 权限 id 列表
     */
    void updateRolePermissions(Long roleId, List<Long> permissionIds);

    /**
     * @brief 审计日志分页
     * @param query 查询条件
     * @return 分页结果
     */
    PageResult<AuditLogResponse> pageAuditLogs(AuditLogQuery query);

    /**
     * @brief 登录日志分页
     * @param username 用户名（可空）
     * @param page 页码
     * @param size 每页条数
     * @return 分页结果
     */
    PageResult<LoginLogResponse> pageLoginLogs(String username, int page, int size);
}
