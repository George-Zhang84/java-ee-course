package com.zhj.newshub.controller.admin;

import com.zhj.newshub.common.Result;
import com.zhj.newshub.dto.request.ScheduleSaveRequest;
import com.zhj.newshub.dto.response.ScheduleVO;
import com.zhj.newshub.entity.CrawlTask;
import com.zhj.newshub.security.SecurityUtils;
import com.zhj.newshub.service.AuditService;
import com.zhj.newshub.service.CrawlScheduleService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端：按新闻源配置定时增量抓取。
 */
@RestController
@RequestMapping("/api/admin/schedules")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminScheduleController {

    private final CrawlScheduleService scheduleService;
    private final AuditService auditService;

    @GetMapping
    public Result<List<ScheduleVO>> list() {
        return Result.ok(scheduleService.list());
    }

    @PutMapping("/{sourceId}")
    public Result<ScheduleVO> update(@PathVariable Long sourceId,
                                     @Valid @RequestBody ScheduleSaveRequest request,
                                     HttpServletRequest http) {
        ScheduleVO vo = scheduleService.update(sourceId, request);
        auditService.record("UPDATE_SCHEDULE", "source:" + sourceId,
                vo.getCron() + " enabled=" + vo.getEnabled(), http);
        return Result.ok(vo);
    }

    @PostMapping("/{sourceId}/run")
    public Result<CrawlTask> runNow(@PathVariable Long sourceId, HttpServletRequest http) {
        CrawlTask task = scheduleService.runNow(sourceId, SecurityUtils.requireUser());
        auditService.record("RUN_SCHEDULE_NOW", "source:" + sourceId, "task:" + task.getId(), http);
        return Result.ok(task);
    }
}
