package com.zhj.cloud.user.controller;

import com.zhj.cloud.common.annotation.RequirePermission;
import com.zhj.cloud.common.result.PageResult;
import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.user.dto.AuditLogQuery;
import com.zhj.cloud.user.dto.AuditLogResponse;
import com.zhj.cloud.user.dto.LoginLogResponse;
import com.zhj.cloud.user.service.AdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * @brief 管理端 · 审计与登录日志
 *
 * 权限码 {@code audit:view}：管理员与超管具备。日志只读，不提供任何删除接口。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminLogController {

    private final AdminService adminService;

    /**
     * @brief 审计日志分页
     * @param query 查询条件
     * @return 分页结果
     */
    @RequirePermission("audit:view")
    @GetMapping("/audit-logs")
    public Result<PageResult<AuditLogResponse>> auditLogs(AuditLogQuery query) {
        return Result.ok(adminService.pageAuditLogs(query));
    }

    /**
     * @brief 登录日志分页
     * @param username 用户名（可空）
     * @param page 页码
     * @param size 每页条数
     * @return 分页结果
     */
    @RequirePermission("audit:view")
    @GetMapping("/login-logs")
    public Result<PageResult<LoginLogResponse>> loginLogs(
            @RequestParam(required = false) String username,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(adminService.pageLoginLogs(username, page, size));
    }
}
