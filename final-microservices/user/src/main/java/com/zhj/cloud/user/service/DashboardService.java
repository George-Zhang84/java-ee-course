package com.zhj.cloud.user.service;

import java.util.List;
import java.util.Map;

/**
 * @brief 数据看板聚合服务
 *
 * 拆库后不能再跨库 join：用户数本地统计，订单与商品指标通过 Feign
 * 向 order / product 的内部统计接口获取，再在这里拼装成前端需要的结构。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public interface DashboardService {

    /**
     * @brief 汇总卡片
     * @return userCount / onSaleCount / pendingCount / orderCount / gmv / todayOrders / todayGmv
     */
    Map<String, Object> summary();

    /**
     * @brief 近 N 日订单与成交额趋势
     * @param days 天数
     * @return statDate / orderCount / gmv 列表
     */
    List<Map<String, Object>> trend(int days);

    /**
     * @brief 分类商品分布
     * @return name / productCount 列表
     */
    List<Map<String, Object>> categories();

    /**
     * @brief 热销商品 TopN
     * @param limit 条数
     * @return productId / title / soldCount / gmv 列表
     */
    List<Map<String, Object>> hotProducts(int limit);
}
