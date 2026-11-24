package com.zhj.newshub.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhj.newshub.common.PageResult;
import com.zhj.newshub.common.Result;
import com.zhj.newshub.dto.response.CrawlMetricsVO;
import com.zhj.newshub.dto.response.DashboardVO;
import com.zhj.newshub.entity.SysAuditLog;
import com.zhj.newshub.mapper.SysAuditLogMapper;
import com.zhj.newshub.service.StatsService;
import com.zhj.newshub.service.impl.CrawlMetricsService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminStatsController {

    private final StatsService statsService;
    private final CrawlMetricsService crawlMetricsService;
    private final SysAuditLogMapper auditLogMapper;

    @GetMapping("/dashboard")
    public Result<DashboardVO> dashboard() {
        return Result.ok(statsService.dashboard());
    }

    /**
     * 线程池 + JVM 实时指标，监控页每 2 秒轮询。
     */
    @GetMapping("/metrics")
    public Result<CrawlMetricsVO> metrics() {
        return Result.ok(crawlMetricsService.snapshot());
    }

    @GetMapping("/audit-logs")
    public Result<PageResult<SysAuditLog>> auditLogs(@RequestParam(defaultValue = "1") @Min(1) long page,
                                                      @RequestParam(defaultValue = "20") @Min(1) @Max(100) long size) {
        Page<SysAuditLog> result = auditLogMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<SysAuditLog>().orderByDesc(SysAuditLog::getId));
        return Result.ok(PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), result.getRecords()));
    }
}
