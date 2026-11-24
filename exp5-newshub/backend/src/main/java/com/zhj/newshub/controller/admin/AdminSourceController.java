package com.zhj.newshub.controller.admin;

import com.zhj.newshub.common.Result;
import com.zhj.newshub.dto.request.SourceSaveRequest;
import com.zhj.newshub.dto.response.SourceTestVO;
import com.zhj.newshub.dto.response.SourceVO;
import com.zhj.newshub.security.SecurityUtils;
import com.zhj.newshub.service.AuditService;
import com.zhj.newshub.service.SourceService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端：新闻源参数化配置。
 */
@RestController
@RequestMapping("/api/admin/sources")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminSourceController {

    private final SourceService sourceService;
    private final AuditService auditService;

    @GetMapping
    public Result<List<SourceVO>> list(@RequestParam(defaultValue = "false") boolean onlyEnabled) {
        return Result.ok(sourceService.list(onlyEnabled));
    }

    @GetMapping("/{id}")
    public Result<SourceVO> get(@PathVariable Long id) {
        return Result.ok(sourceService.get(id));
    }

    @PostMapping
    public Result<SourceVO> create(@Valid @RequestBody SourceSaveRequest request, HttpServletRequest http) {
        SourceVO vo = sourceService.create(request);
        auditService.record("CREATE_SOURCE", "source:" + vo.getId(), vo.getName(), http);
        return Result.ok(vo);
    }

    @PutMapping("/{id}")
    public Result<SourceVO> update(@PathVariable Long id, @Valid @RequestBody SourceSaveRequest request,
                                   HttpServletRequest http) {
        SourceVO vo = sourceService.update(id, request);
        auditService.record("UPDATE_SOURCE", "source:" + id, vo.getName(), http);
        return Result.ok(vo);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id, HttpServletRequest http) {
        sourceService.delete(id);
        auditService.record("DELETE_SOURCE", "source:" + id, null, http);
        return Result.ok();
    }

    /**
     * 用已保存的配置试跑。
     */
    @PostMapping("/{id}/test")
    public Result<SourceTestVO> test(@PathVariable Long id) {
        return Result.ok(sourceService.test(id));
    }

    /**
     * 用表单中尚未保存的配置试跑，方便调选择器。
     */
    @PostMapping("/test")
    public Result<SourceTestVO> testConfig(@Valid @RequestBody SourceSaveRequest request) {
        return Result.ok(sourceService.testConfig(request));
    }
}
