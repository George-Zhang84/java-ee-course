package com.zhj.cloud.user.controller;

import com.zhj.cloud.common.annotation.Audit;
import com.zhj.cloud.common.annotation.RequirePermission;
import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.user.dto.PermissionResponse;
import com.zhj.cloud.user.dto.RolePermissionRequest;
import com.zhj.cloud.user.dto.RoleResponse;
import com.zhj.cloud.user.service.AdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * @brief 管理端 · 角色与权限
 *
 * 权限码 {@code role:manage} 只授予超级管理员：管理员能管用户，但不能改权限矩阵，
 * 这是最小权限原则在接口层的体现。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminRoleController {

    private final AdminService adminService;

    /**
     * @brief 角色列表（含已分配权限 id）
     * @return 角色列表
     */
    @RequirePermission("role:manage")
    @GetMapping("/roles")
    public Result<List<RoleResponse>> roles() {
        return Result.ok(adminService.listRoles());
    }

    /**
     * @brief 全量权限清单
     * @return 权限列表
     */
    @RequirePermission("role:manage")
    @GetMapping("/permissions")
    public Result<List<PermissionResponse>> permissions() {
        return Result.ok(adminService.listPermissions());
    }

    /**
     * @brief 重新分配角色权限（全量覆盖）
     * @param id 角色 id
     * @param request 权限 id 列表
     * @return 提示信息
     */
    @RequirePermission("role:manage")
    @Audit(module = "用户", action = "分配角色权限")
    @PutMapping("/roles/{id}/permissions")
    public Result<Void> updatePermissions(@PathVariable Long id,
                                          @Valid @RequestBody RolePermissionRequest request) {
        adminService.updateRolePermissions(id, request.getPermissionIds());
        return Result.ok("权限已更新，相关用户刷新后生效", null);
    }
}
