package com.zhj.cloud.order.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * @brief 订单汇总指标（看板卡片）
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class OrderSummaryStat {

    /** @brief 累计订单数 */
    private Long orderCount;

    /** @brief 累计成交额 */
    private BigDecimal gmv;

    /** @brief 今日订单数 */
    private Long todayOrders;

    /** @brief 今日成交额 */
    private BigDecimal todayGmv;
}
