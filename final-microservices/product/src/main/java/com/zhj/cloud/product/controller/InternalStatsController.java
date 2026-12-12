package com.zhj.cloud.product.controller;

import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.product.dto.CategoryStat;
import com.zhj.cloud.product.mapper.ProductStatsMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * @brief 内部商品统计接口（供 user 服务聚合数据看板）
 *
 * 只读、只走服务间签名调用；权限校验由聚合端负责。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@RestController
@RequestMapping("/internal/stats/products")
@RequiredArgsConstructor
public class InternalStatsController {

    private final ProductStatsMapper statsMapper;

    /**
     * @brief 商品汇总指标
     * @return {@code onSaleCount} 在售数、{@code pendingCount} 待审核数
     */
    @GetMapping("/summary")
    public Result<Map<String, Long>> summary() {
        Map<String, Long> body = new LinkedHashMap<>();
        body.put("onSaleCount", statsMapper.countOnSale());
        body.put("pendingCount", statsMapper.countPending());
        return Result.ok(body);
    }

    /**
     * @brief 各分类商品数量
     * @return 分类统计列表
     */
    @GetMapping("/categories")
    public Result<List<CategoryStat>> categories() {
        return Result.ok(statsMapper.categoryStats());
    }
}
