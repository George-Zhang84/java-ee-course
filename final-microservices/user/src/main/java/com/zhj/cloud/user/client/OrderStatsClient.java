package com.zhj.cloud.user.client;

import com.zhj.cloud.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;

/**
 * @brief 订单统计 Feign 客户端（数据看板聚合用）
 *
 * <p>返回值用 Map 透传：user 服务只做拼装，不关心字段细节，
 * 避免在两个服务里维护两份同构 DTO。路径写全，不使用 {@code path} 前缀。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@FeignClient(name = "trade-order", contextId = "orderStatsClient")
public interface OrderStatsClient {

    /**
     * @brief 订单汇总指标
     * @return orderCount / gmv / todayOrders / todayGmv
     */
    @GetMapping("/internal/stats/orders/summary")
    Result<Map<String, Object>> summary();

    /**
     * @brief 近 N 日趋势
     * @param days 天数
     * @return 趋势点列表
     */
    @GetMapping("/internal/stats/orders/trend")
    Result<List<Map<String, Object>>> trend(@RequestParam("days") int days);

    /**
     * @brief 热销商品 TopN
     * @param limit 条数
     * @return 热销商品列表
     */
    @GetMapping("/internal/stats/orders/hot-products")
    Result<List<Map<String, Object>>> hotProducts(@RequestParam("limit") int limit);
}
