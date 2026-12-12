package com.zhj.cloud.user.controller;

import com.zhj.cloud.common.annotation.Audit;
import com.zhj.cloud.common.annotation.RequirePermission;
import com.zhj.cloud.common.result.PageResult;
import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.user.dto.AdminUserResponse;
import com.zhj.cloud.user.dto.UserQuery;
import com.zhj.cloud.user.dto.UserStatusRequest;
import com.zhj.cloud.user.service.AdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * @brief 管理端 · 用户管理
 *
 * 权限码 {@code user:manage}：管理员与超管具备，普通用户不具备。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminUserController {

    private final AdminService adminService;

    /**
     * @brief 用户分页（含角色）
     * @param query 查询条件
     * @return 分页结果
     */
    @RequirePermission("user:manage")
    @GetMapping("/users")
    public Result<PageResult<AdminUserResponse>> users(UserQuery query) {
        return Result.ok(adminService.pageUsers(query));
    }

    /**
     * @brief 启用/禁用用户
     * @param id 用户 id
     * @param request 状态请求
     * @return 提示信息
     */
    @RequirePermission("user:manage")
    @Audit(module = "用户", action = "启禁用用户")
    @PutMapping("/users/{id}/status")
    public Result<Void> changeStatus(@PathVariable Long id,
                                     @Valid @RequestBody UserStatusRequest request) {
        adminService.changeUserStatus(id, request.getStatus());
        return Result.ok(request.getStatus() == 1 ? "账号已启用" : "账号已禁用", null);
    }

    /**
     * @brief 重置用户密码（返回一次性明文）
     * @param id 用户 id
     * @return 明文密码
     */
    @RequirePermission("user:manage")
    @Audit(module = "用户", action = "重置密码", saveParams = false)
    @PutMapping("/users/{id}/reset-password")
    public Result<Map<String, String>> resetPassword(@PathVariable Long id) {
        String password = adminService.resetPassword(id);
        return Result.ok("密码已重置，请转告用户", Map.of("password", password));
    }
}
