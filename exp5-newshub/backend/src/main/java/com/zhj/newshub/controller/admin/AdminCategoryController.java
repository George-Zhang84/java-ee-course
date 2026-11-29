package com.zhj.newshub.controller.admin;

import com.zhj.newshub.common.Result;
import com.zhj.newshub.dto.request.CategorySaveRequest;
import com.zhj.newshub.dto.response.CategoryVO;
import com.zhj.newshub.service.AuditService;
import com.zhj.newshub.service.CategoryService;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端：新闻分类维护。无新闻源/新闻引用时允许删除，有引用时由业务层拒绝。
 */
@RestController
@RequestMapping("/api/admin/categories")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminCategoryController {

    private final CategoryService categoryService;
    private final AuditService auditService;

    @GetMapping
    public Result<List<CategoryVO>> list() {
        return Result.ok(categoryService.listAll());
    }

    @PostMapping
    public Result<CategoryVO> create(@Valid @RequestBody CategorySaveRequest request, HttpServletRequest http) {
        CategoryVO vo = categoryService.create(request);
        auditService.record("CREATE_CATEGORY", "category:" + vo.getId(), vo.getName(), http);
        return Result.ok(vo);
    }

    @PutMapping("/{id}")
    public Result<CategoryVO> update(@PathVariable Long id,
                                     @Valid @RequestBody CategorySaveRequest request,
                                     HttpServletRequest http) {
        CategoryVO vo = categoryService.update(id, request);
        auditService.record("UPDATE_CATEGORY", "category:" + id, vo.getName(), http);
        return Result.ok(vo);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id, HttpServletRequest http) {
        categoryService.delete(id);
        auditService.record("DELETE_CATEGORY", "category:" + id, "deleted", http);
        return Result.ok(null);
    }
}
