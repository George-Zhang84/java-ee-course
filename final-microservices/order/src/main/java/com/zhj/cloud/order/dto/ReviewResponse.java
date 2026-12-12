package com.zhj.cloud.order.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * @brief 评价响应
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@Builder
public class ReviewResponse {

    private Long id;

    private Long orderId;

    private Long productId;

    private Integer score;

    private String content;

    /** @brief BUYER / SELLER，前端据此显示"买家评价"/"卖家评价" */
    private String reviewerRole;

    private Long reviewerId;

    private String reviewerNickname;

    private Long revieweeId;

    private LocalDateTime createTime;
}
