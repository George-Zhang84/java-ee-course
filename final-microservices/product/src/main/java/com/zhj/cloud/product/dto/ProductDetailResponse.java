package com.zhj.cloud.product.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * @brief 商品详情（{@code minPrice} 仅卖家本人与管理员可见）
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@Builder
public class ProductDetailResponse {

    private Long id;
    private String title;
    private String description;
    private BigDecimal price;
    private BigDecimal minPrice;
    private Integer allowBargain;
    private String conditionLevel;
    private String location;
    private String coverUrl;
    private List<String> images;
    private Long categoryId;
    private String categoryName;
    private Long sellerId;
    private String sellerNickname;
    private String sellerAvatar;
    private Integer sellerCreditScore;
    private String status;
    private String statusText;
    private String auditRemark;
    private Integer views;
    private LocalDateTime createTime;
    private Boolean favorited;
    private Boolean owner;
}
