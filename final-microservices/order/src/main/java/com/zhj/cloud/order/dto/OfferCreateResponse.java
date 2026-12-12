package com.zhj.cloud.order.dto;

import lombok.Builder;
import lombok.Data;

/**
 * @brief 出价结果
 *
 * <p>出价有两条截然不同的结局：普通报价（等待卖家处理）与达到底价自动成交（直接生成订单）。
 * 用一个 {@code autoAccepted} 标记 + 可选 {@code orderId} 表达，前端据此决定提示语与跳转。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@Builder
public class OfferCreateResponse {

    private Long offerId;

    /** @brief 是否达到底价自动成交 */
    private Boolean autoAccepted;

    /** @brief 自动成交时生成的订单 id */
    private Long orderId;

    private String message;
}
