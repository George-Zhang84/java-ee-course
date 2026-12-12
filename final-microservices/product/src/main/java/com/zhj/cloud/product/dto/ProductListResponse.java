package com.zhj.cloud.product.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * @brief 商品列表项（公开列表 / 我的商品 / 管理端共用）
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@Builder
public class ProductListResponse {

    private Long id;
    private String title;
    private BigDecimal price;
    private String coverUrl;
    private String conditionLevel;
    private String location;
    private Long categoryId;
    private String categoryName;
    private Long sellerId;
    private String sellerNickname;
    private Integer allowBargain;
    private String status;
    private String statusText;
    private Integer views;
    private LocalDateTime createTime;
}
