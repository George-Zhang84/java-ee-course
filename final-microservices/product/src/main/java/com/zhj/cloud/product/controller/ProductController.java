package com.zhj.cloud.product.controller;

import com.zhj.cloud.common.annotation.RequirePermission;
import com.zhj.cloud.common.result.PageResult;
import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.product.dto.ProductCreateRequest;
import com.zhj.cloud.product.dto.ProductDetailResponse;
import com.zhj.cloud.product.dto.ProductListResponse;
import com.zhj.cloud.product.dto.ProductQuery;
import com.zhj.cloud.product.dto.ProductStatusRequest;
import com.zhj.cloud.product.dto.ProductUpdateRequest;
import com.zhj.cloud.product.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * @brief 商品接口（浏览公开，写操作需权限码）
 *
 * 纵向权限（能不能发布/编辑）由 {@code @RequirePermission} 控制；
 * 横向权限（是不是你的商品）由 Service 层校验，两者缺一不可。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    /**
     * @brief 商品列表（公开）
     * @param query 查询条件
     * @return 分页结果
     */
    @GetMapping
    public Result<PageResult<ProductListResponse>> list(ProductQuery query) {
        return Result.ok(productService.pagePublic(query));
    }

    /**
     * @brief 我发布的商品
     * @param query 查询条件
     * @return 分页结果
     */
    @GetMapping("/mine")
    public Result<PageResult<ProductListResponse>> mine(ProductQuery query) {
        return Result.ok(productService.pageMine(query));
    }

    /**
     * @brief 商品详情（浏览量 +1，底价仅卖家与管理员可见）
     * @param id 商品 id
     * @return 详情
     */
    @GetMapping("/{id}")
    public Result<ProductDetailResponse> detail(@PathVariable Long id) {
        return Result.ok(productService.detail(id));
    }

    /**
     * @brief 发布商品（进入待审核）
     * @param request 发布请求
     * @return 商品 id
     */
    @RequirePermission("product:publish")
    @PostMapping
    public Result<Long> create(@Valid @RequestBody ProductCreateRequest request) {
        return Result.ok("发布成功，等待管理员审核", productService.create(request));
    }

    /**
     * @brief 编辑商品（编辑后重新进入待审核）
     * @param id 商品 id
     * @param request 编辑请求
     * @return 空响应
     */
    @RequirePermission("product:edit")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id,
                               @Valid @RequestBody ProductUpdateRequest request) {
        productService.update(id, request);
        return Result.ok("修改成功", null);
    }

    /**
     * @brief 上架/下架
     * @param id 商品 id
     * @param request 状态请求
     * @return 空响应
     */
    @RequirePermission("product:offline")
    @PutMapping("/{id}/status")
    public Result<Void> changeStatus(@PathVariable Long id,
                                     @Valid @RequestBody ProductStatusRequest request) {
        productService.changeStatus(id, request.getStatus());
        return Result.ok("操作成功", null);
    }

    /**
     * @brief 删除商品（逻辑删除）
     * @param id 商品 id
     * @return 空响应
     */
    @RequirePermission("product:edit")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        productService.delete(id);
        return Result.ok("删除成功", null);
    }
}
