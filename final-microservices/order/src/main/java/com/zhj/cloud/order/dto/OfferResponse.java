package com.zhj.cloud.order.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * @brief 报价单响应
 *
 * <p>列表页要展示商品标题、封面、挂牌价，这些来自 product 服务；
 * 为了不做 N+1 远程调用，按批把商品 id 去重后一次取回，在内存里拼装。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@Builder
public class OfferResponse {

    private Long id;

    private Long productId;

    private String productTitle;

    private String productCover;

    /** @brief 商品挂牌价，便于买家对比自己的出价 */
    private BigDecimal productPrice;

    private BigDecimal offerPrice;

    private String message;

    private String status;

    private String statusText;

    private Long buyerId;

    private String buyerNickname;

    /** @brief 出价买家的信用分，供卖家决定接受或拒绝；用户服务不可用时为 null */
    private Integer buyerCreditScore;

    private Long sellerId;

    private String sellerNickname;

    private LocalDateTime expireTime;

    private LocalDateTime handledTime;

    private LocalDateTime createTime;

    /** @brief 当前用户是否可以接受/拒绝（卖家 + PENDING） */
    private Boolean canHandle;

    /** @brief 当前用户是否可以撤回（买家 + PENDING） */
    private Boolean canCancel;
}
