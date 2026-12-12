package com.zhj.cloud.product.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

/**
 * @brief 商品下单所需的最小信息（内部接口返回，供 order 服务使用）
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@Builder
public class ProductBrief {

    private Long id;
    private Long sellerId;
    private String title;
    private String coverUrl;
    private BigDecimal price;
    private BigDecimal minPrice;
    private String status;
    private Integer allowBargain;
}
