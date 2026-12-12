package com.zhj.cloud.order.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * @brief 订单响应
 *
 * {@code canPay/canShip/canConfirm/canCancel} 由后端根据"状态 + 当前用户角色"算好，
 * 前端只负责渲染按钮，避免前后端各算一套规则。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@Builder
public class OrderResponse {

    private Long id;
    private String orderNo;
    private Long productId;
    private String productTitle;
    private String productCover;
    private BigDecimal amount;
    private String origin;
    private String originText;
    private Long offerId;
    private String status;
    private String statusText;
    private Long buyerId;
    private String buyerNickname;
    private Long sellerId;
    private String sellerNickname;
    private LocalDateTime createTime;
    private LocalDateTime payTime;
    private LocalDateTime shipTime;
    private LocalDateTime finishTime;
    private String cancelReason;

    private Boolean canPay;
    private Boolean canShip;
    private Boolean canConfirm;
    private Boolean canCancel;
    private Boolean reviewed;
}
