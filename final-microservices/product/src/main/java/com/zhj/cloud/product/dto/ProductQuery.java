package com.zhj.cloud.product.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * @brief 商品查询条件
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
public class ProductQuery {

    /** @brief 标题关键词 */
    private String keyword;

    private Long categoryId;

    private BigDecimal minPrice;

    private BigDecimal maxPrice;

    /** @brief 排序：price_asc / price_desc / newest / views */
    private String sort;

    /** @brief "我的商品"按状态筛选 */
    private String status;

    private Integer page = 1;

    private Integer size = 12;
}
