package com.zhj.cloud.order.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * @brief 订单趋势点（按日聚合）
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TrendPointStat {

    /** @brief 日期，格式 yyyy-MM-dd */
    private String statDate;

    /** @brief 当日下单数（含未支付、已取消） */
    private Long orderCount;

    /** @brief 当日成交额（只计已支付及之后状态） */
    private BigDecimal gmv;
}
