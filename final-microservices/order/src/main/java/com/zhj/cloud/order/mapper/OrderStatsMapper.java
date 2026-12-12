package com.zhj.cloud.order.mapper;

import com.zhj.cloud.order.dto.HotProductStat;
import com.zhj.cloud.order.dto.TrendPointStat;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * @brief 订单统计 Mapper（数据看板专用，只读聚合）
 *
 * <p>GMV 口径与实验四一致：只统计 PAID / SHIPPED / COMPLETED 三种状态，
 * 未支付、支付中与已取消都不算成交，避免看板虚高。
 *
 * <p>热销榜直接使用订单表里的商品标题快照，不需要回查 product 服务，
 * 也就不会出现跨库 join。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public interface OrderStatsMapper {

    /** @brief 成交状态集合（SQL 片段） */
    String DEAL_STATUS = "('PAID', 'SHIPPED', 'COMPLETED')";

    /**
     * @brief 订单总数
     * @return 订单数
     */
    @Select("SELECT COUNT(*) FROM `order`")
    long countOrders();

    /**
     * @brief 累计成交额
     * @return GMV
     */
    @Select("SELECT COALESCE(SUM(amount), 0) FROM `order` WHERE status IN " + DEAL_STATUS)
    BigDecimal sumGmv();

    /**
     * @brief 指定时间之后创建的订单数
     * @param start 起始时间（含）
     * @return 订单数
     */
    @Select("SELECT COUNT(*) FROM `order` WHERE create_time >= #{start}")
    long countOrdersSince(@Param("start") LocalDateTime start);

    /**
     * @brief 指定时间之后的成交额
     * @param start 起始时间（含）
     * @return GMV
     */
    @Select("SELECT COALESCE(SUM(amount), 0) FROM `order` "
            + "WHERE create_time >= #{start} AND status IN " + DEAL_STATUS)
    BigDecimal sumGmvSince(@Param("start") LocalDateTime start);

    /**
     * @brief 按日聚合的订单数与成交额（只返回有订单的日期，空档由服务层补零）
     * @param start 起始时间（含）
     * @return 趋势点列表，按日期升序
     */
    @Select("SELECT DATE_FORMAT(create_time, '%Y-%m-%d') AS statDate, COUNT(*) AS orderCount, "
            + "COALESCE(SUM(CASE WHEN status IN " + DEAL_STATUS + " THEN amount ELSE 0 END), 0) AS gmv "
            + "FROM `order` WHERE create_time >= #{start} "
            + "GROUP BY DATE_FORMAT(create_time, '%Y-%m-%d') ORDER BY statDate")
    List<TrendPointStat> trendSince(@Param("start") LocalDateTime start);

    /**
     * @brief 热销商品 TopN（按成交笔数降序，其次按成交额）
     * @param limit 返回条数
     * @return 热销商品列表
     */
    @Select("SELECT product_id AS productId, MAX(product_title) AS title, COUNT(*) AS soldCount, "
            + "COALESCE(SUM(amount), 0) AS gmv FROM `order` WHERE status IN " + DEAL_STATUS + " "
            + "GROUP BY product_id ORDER BY soldCount DESC, gmv DESC LIMIT #{limit}")
    List<HotProductStat> hotProducts(@Param("limit") int limit);
}
