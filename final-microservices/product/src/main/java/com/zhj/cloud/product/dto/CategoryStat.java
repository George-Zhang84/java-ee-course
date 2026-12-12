package com.zhj.cloud.product.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @brief 分类商品数量统计项
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CategoryStat {

    /** @brief 分类名称 */
    private String name;

    /** @brief 该分类下的商品数 */
    private Long productCount;
}
