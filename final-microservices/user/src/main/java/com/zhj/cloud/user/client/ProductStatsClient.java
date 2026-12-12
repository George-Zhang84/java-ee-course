package com.zhj.cloud.user.client;

import com.zhj.cloud.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;
import java.util.Map;

/**
 * @brief 商品统计 Feign 客户端（数据看板聚合用）
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@FeignClient(name = "trade-product", contextId = "productStatsClient")
public interface ProductStatsClient {

    /**
     * @brief 商品汇总指标
     * @return onSaleCount / pendingCount
     */
    @GetMapping("/internal/stats/products/summary")
    Result<Map<String, Object>> summary();

    /**
     * @brief 各分类商品数量
     * @return name / productCount 列表
     */
    @GetMapping("/internal/stats/products/categories")
    Result<List<Map<String, Object>>> categories();
}
