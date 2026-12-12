package com.zhj.cloud.user.controller;

import com.zhj.cloud.common.annotation.RequirePermission;
import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.user.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * @brief 管理端 · 数据看板
 *
 * 路径与实验四保持一致（{@code /api/admin/dashboard/*}），前端无需改动。
 * 权限码 {@code dashboard:view}：管理员与超管具备。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@RestController
@RequestMapping("/api/admin/dashboard")
@RequiredArgsConstructor
public class AdminDashboardController {

    private final DashboardService dashboardService;

    /**
     * @brief 汇总卡片
     * @return 用户、商品、订单与成交额指标
     */
    @RequirePermission("dashboard:view")
    @GetMapping("/summary")
    public Result<Map<String, Object>> summary() {
        return Result.ok(dashboardService.summary());
    }

    /**
     * @brief 近 N 日趋势
     * @param days 天数，默认 7
     * @return 趋势点列表
     */
    @RequirePermission("dashboard:view")
    @GetMapping("/trend")
    public Result<List<Map<String, Object>>> trend(@RequestParam(defaultValue = "7") int days) {
        return Result.ok(dashboardService.trend(days));
    }

    /**
     * @brief 分类商品分布
     * @return 分类统计列表
     */
    @RequirePermission("dashboard:view")
    @GetMapping("/categories")
    public Result<List<Map<String, Object>>> categories() {
        return Result.ok(dashboardService.categories());
    }

    /**
     * @brief 热销商品 TopN
     * @param limit 条数，默认 5
     * @return 热销商品列表
     */
    @RequirePermission("dashboard:view")
    @GetMapping("/hot-products")
    public Result<List<Map<String, Object>>> hotProducts(@RequestParam(defaultValue = "5") int limit) {
        return Result.ok(dashboardService.hotProducts(limit));
    }
}
