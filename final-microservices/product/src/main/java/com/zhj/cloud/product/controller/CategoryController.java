package com.zhj.cloud.product.controller;

import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.product.dto.CategoryResponse;
import com.zhj.cloud.product.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * @brief 分类接口（公开）
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final ProductService productService;

    /**
     * @brief 分类列表
     * @return 分类列表
     */
    @GetMapping
    public Result<List<CategoryResponse>> list() {
        return Result.ok(productService.listCategories());
    }
}
