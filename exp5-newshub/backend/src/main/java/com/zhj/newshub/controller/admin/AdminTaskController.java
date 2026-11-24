package com.zhj.newshub.controller.admin;

import com.zhj.newshub.common.PageResult;
import com.zhj.newshub.common.Result;
import com.zhj.newshub.dto.request.ItemQuery;
import com.zhj.newshub.dto.request.LogQuery;
import com.zhj.newshub.dto.request.TaskQuery;
import com.zhj.newshub.dto.request.TaskStartRequest;
import com.zhj.newshub.entity.CrawlItem;
import com.zhj.newshub.entity.CrawlLog;
import com.zhj.newshub.entity.CrawlTask;
import com.zhj.newshub.security.LoginUser;
import com.zhj.newshub.security.SecurityUtils;
import com.zhj.newshub.service.AuditService;
import com.zhj.newshub.service.CrawlTaskService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端：抓取任务、失败重试、断点续爬、日志。
 */
@RestController
@RequestMapping("/api/admin/tasks")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminTaskController {

    private final CrawlTaskService crawlTaskService;
    private final AuditService auditService;

    @GetMapping
    public Result<PageResult<CrawlTask>> page(@Valid @ModelAttribute TaskQuery query) {
        return Result.ok(crawlTaskService.page(query));
    }

    @PostMapping
    public Result<CrawlTask> start(@Valid @RequestBody TaskStartRequest request, HttpServletRequest http) {
        CrawlTask task = crawlTaskService.start(request, SecurityUtils.requireUser());
        auditService.record("START_TASK", "task:" + task.getId(),
                task.getSourceName() + " " + request.getMode(), http);
        return Result.ok(task);
    }

    @GetMapping("/{id}")
    public Result<CrawlTask> get(@PathVariable Long id) {
        return Result.ok(crawlTaskService.get(id));
    }

    @PostMapping("/{id}/cancel")
    public Result<Void> cancel(@PathVariable Long id, HttpServletRequest http) {
        crawlTaskService.cancel(id, SecurityUtils.requireUser());
        auditService.record("CANCEL_TASK", "task:" + id, null, http);
        return Result.ok();
    }

    /**
     * 断点续爬 / 失败重试：只处理原任务未完成和失败的条目。
     */
    @PostMapping("/{id}/resume")
    public Result<CrawlTask> resume(@PathVariable Long id, HttpServletRequest http) {
        LoginUser user = SecurityUtils.requireUser();
        CrawlTask task = crawlTaskService.resume(id, user);
        auditService.record("RESUME_TASK", "task:" + id, "newTask:" + task.getId(), http);
        return Result.ok(task);
    }

    @GetMapping("/{id}/items")
    public Result<PageResult<CrawlItem>> items(@PathVariable Long id, @Valid @ModelAttribute ItemQuery query) {
        return Result.ok(crawlTaskService.items(id, query));
    }

    @GetMapping("/{id}/logs")
    public Result<PageResult<CrawlLog>> logs(@PathVariable Long id, @Valid @ModelAttribute LogQuery query) {
        return Result.ok(crawlTaskService.logs(id, query));
    }
}
