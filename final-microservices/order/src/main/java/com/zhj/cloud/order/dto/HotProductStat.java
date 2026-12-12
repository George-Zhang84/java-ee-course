package com.zhj.cloud.order.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * @brief 热销商品统计项
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class HotProductStat {

    /** @brief 商品 id */
    private Long productId;

    /** @brief 商品标题（取自订单快照） */
    private String title;

    /** @brief 成交笔数 */
    private Long soldCount;

    /** @brief 成交额 */
    private BigDecimal gmv;
}
