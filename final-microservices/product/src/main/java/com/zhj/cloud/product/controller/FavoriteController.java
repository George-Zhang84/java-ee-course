package com.zhj.cloud.product.controller;

import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.product.dto.ProductListResponse;
import com.zhj.cloud.product.service.FavoriteService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * @brief 收藏接口（均需登录）
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@RestController
@RequestMapping("/api/favorites")
@RequiredArgsConstructor
public class FavoriteController {

    private final FavoriteService favoriteService;

    /**
     * @brief 我的收藏
     * @return 商品列表
     */
    @GetMapping
    public Result<List<ProductListResponse>> list() {
        return Result.ok(favoriteService.listMine());
    }

    /**
     * @brief 收藏（幂等）
     * @param productId 商品 id
     * @return 空响应
     */
    @PostMapping("/{productId}")
    public Result<Void> add(@PathVariable Long productId) {
        favoriteService.add(productId);
        return Result.ok();
    }

    /**
     * @brief 取消收藏（幂等）
     * @param productId 商品 id
     * @return 空响应
     */
    @DeleteMapping("/{productId}")
    public Result<Void> remove(@PathVariable Long productId) {
        favoriteService.remove(productId);
        return Result.ok();
    }
}
