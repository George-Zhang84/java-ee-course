package com.zhj.cloud.order.controller;

import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.order.dto.HotProductStat;
import com.zhj.cloud.order.dto.OrderSummaryStat;
import com.zhj.cloud.order.dto.TrendPointStat;
import com.zhj.cloud.order.mapper.OrderStatsMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * @brief 内部订单统计接口（供 user 服务聚合数据看板）
 *
 * 只读、只走服务间签名调用：网关不转发 {@code /internal/**}，
 * 无签名直连会被 IdentityContextFilter 拒绝。权限校验（dashboard:view）
 * 由聚合端 user 服务负责，这里只提供数据。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@RestController
@RequestMapping("/internal/stats/orders")
@RequiredArgsConstructor
public class InternalStatsController {

    /** @brief 趋势最多回看天数 */
    private static final int MAX_DAYS = 90;

    /** @brief 热销榜最多条数 */
    private static final int MAX_LIMIT = 20;

    private final OrderStatsMapper statsMapper;

    /**
     * @brief 订单汇总指标
     * @return 累计与今日的订单数、成交额
     */
    @GetMapping("/summary")
    public Result<OrderSummaryStat> summary() {
        LocalDateTime todayStart = LocalDate.now().atStartOfDay();
        return Result.ok(new OrderSummaryStat(
                statsMapper.countOrders(),
                statsMapper.sumGmv(),
                statsMapper.countOrdersSince(todayStart),
                statsMapper.sumGmvSince(todayStart)));
    }

    /**
     * @brief 近 N 日趋势，没有订单的日期补零，保证横轴连续
     * @param days 天数（含今天），取值被限制在 1~90
     * @return 按日期升序的趋势点
     */
    @GetMapping("/trend")
    public Result<List<TrendPointStat>> trend(@RequestParam(defaultValue = "7") int days) {
        int span = Math.max(1, Math.min(days, MAX_DAYS));
        LocalDate first = LocalDate.now().minusDays(span - 1L);
        Map<String, TrendPointStat> byDate = statsMapper.trendSince(first.atStartOfDay()).stream()
                .collect(Collectors.toMap(TrendPointStat::getStatDate, Function.identity()));

        List<TrendPointStat> points = new ArrayList<>(span);
        for (int i = 0; i < span; i++) {
            String date = first.plusDays(i).toString();
            points.add(byDate.getOrDefault(date, new TrendPointStat(date, 0L, BigDecimal.ZERO)));
        }
        return Result.ok(points);
    }

    /**
     * @brief 热销商品 TopN
     * @param limit 条数，取值被限制在 1~20
     * @return 热销商品列表
     */
    @GetMapping("/hot-products")
    public Result<List<HotProductStat>> hotProducts(@RequestParam(defaultValue = "5") int limit) {
        return Result.ok(statsMapper.hotProducts(Math.max(1, Math.min(limit, MAX_LIMIT))));
    }
}
