package com.zhj.cloud.product.service;

import com.zhj.cloud.product.dto.ProductListResponse;

import java.util.List;

/**
 * @brief 收藏服务
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public interface FavoriteService {

    /**
     * @brief 我的收藏
     * @return 收藏的商品列表
     */
    List<ProductListResponse> listMine();

    /**
     * @brief 收藏（幂等）
     * @param productId 商品 id
     */
    void add(Long productId);

    /**
     * @brief 取消收藏（幂等）
     * @param productId 商品 id
     */
    void remove(Long productId);
}
