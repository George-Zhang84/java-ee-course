package com.zhj.cloud.user.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.user.client.OrderStatsClient;
import com.zhj.cloud.user.client.ProductStatsClient;
import com.zhj.cloud.user.entity.SysUser;
import com.zhj.cloud.user.mapper.SysUserMapper;
import com.zhj.cloud.user.service.DashboardService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * @brief 数据看板聚合实现
 *
 * <p><b>降级策略</b>：看板是只读展示，任何一个下游不可用都不应让整页报错。
 * 远程调用失败时汇总卡片对应字段返回 0、列表返回空，并在日志里记一条 warn；
 * 前端照常渲染，管理员能看到"部分数据为 0"而不是一个错误弹窗。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private final SysUserMapper userMapper;

    private final OrderStatsClient orderStatsClient;

    private final ProductStatsClient productStatsClient;

    @Override
    public Map<String, Object> summary() {
        Map<String, Object> body = new LinkedHashMap<>();
        // 逻辑删除由 MyBatis-Plus 全局配置自动追加 deleted = 0
        body.put("userCount", userMapper.selectCount(Wrappers.<SysUser>lambdaQuery()));

        Map<String, Object> product = fetch(productStatsClient::summary, Map.of(), "商品汇总");
        body.put("onSaleCount", product.getOrDefault("onSaleCount", 0));
        body.put("pendingCount", product.getOrDefault("pendingCount", 0));

        Map<String, Object> order = fetch(orderStatsClient::summary, Map.of(), "订单汇总");
        body.put("orderCount", order.getOrDefault("orderCount", 0));
        body.put("gmv", order.getOrDefault("gmv", BigDecimal.ZERO));
        body.put("todayOrders", order.getOrDefault("todayOrders", 0));
        body.put("todayGmv", order.getOrDefault("todayGmv", BigDecimal.ZERO));
        return body;
    }

    @Override
    public List<Map<String, Object>> trend(int days) {
        return fetch(() -> orderStatsClient.trend(days), List.of(), "订单趋势");
    }

    @Override
    public List<Map<String, Object>> categories() {
        return fetch(productStatsClient::categories, List.of(), "分类分布");
    }

    @Override
    public List<Map<String, Object>> hotProducts(int limit) {
        return fetch(() -> orderStatsClient.hotProducts(limit), List.of(), "热销商品");
    }

    /**
     * @brief 调用下游统计接口，失败时返回兜底值
     * @param call 远程调用
     * @param fallback 兜底值
     * @param action 动作名（日志用）
     * @param <T> 数据类型
     * @return 下游数据或兜底值
     */
    private <T> T fetch(Supplier<Result<T>> call, T fallback, String action) {
        try {
            Result<T> result = call.get();
            if (result != null && result.isSuccess() && result.getData() != null) {
                return result.getData();
            }
            log.warn("看板数据获取失败 action={} code={}", action, result == null ? null : result.getCode());
        } catch (Exception ex) {
            log.warn("看板数据获取异常，已降级 action={}：{}", action, ex.getMessage());
        }
        return fallback;
    }
}
