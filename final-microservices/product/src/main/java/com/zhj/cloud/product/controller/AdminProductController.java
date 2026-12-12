package com.zhj.cloud.product.controller;

import com.zhj.cloud.common.annotation.RequirePermission;
import com.zhj.cloud.common.result.PageResult;
import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.product.dto.ProductAuditRequest;
import com.zhj.cloud.product.dto.ProductListResponse;
import com.zhj.cloud.product.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * @brief 管理端 · 商品审核
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@RestController
@RequestMapping("/api/admin/products")
@RequiredArgsConstructor
public class AdminProductController {

    private final ProductService productService;

    /**
     * @brief 商品列表（可按状态筛选，默认全部）
     * @param status 状态
     * @param page 页码
     * @param size 每页条数
     * @return 分页结果
     */
    @RequirePermission("product:audit")
    @GetMapping
    public Result<PageResult<ProductListResponse>> list(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(productService.pageAdmin(status, page, size));
    }

    /**
     * @brief 审核商品（通过/驳回）
     * @param id 商品 id
     * @param request 审核请求
     * @return 空响应
     */
    @RequirePermission("product:audit")
    @PostMapping("/{id}/audit")
    public Result<Void> audit(@PathVariable Long id,
                              @Valid @RequestBody ProductAuditRequest request) {
        productService.audit(id, request);
        return Result.ok("审核完成", null);
    }

    /**
     * @brief 强制下架
     * @param id 商品 id
     * @return 空响应
     */
    @RequirePermission("product:force-offline")
    @PostMapping("/{id}/force-offline")
    public Result<Void> forceOffline(@PathVariable Long id) {
        productService.forceOffline(id);
        return Result.ok("已强制下架", null);
    }
}
