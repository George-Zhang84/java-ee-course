package com.zhj.cloud.product.dto;

import com.zhj.cloud.product.entity.Category;
import lombok.Builder;
import lombok.Data;

/**
 * @brief 分类响应
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@Builder
public class CategoryResponse {

    private Long id;
    private String name;
    private String icon;
    private Integer sort;

    /**
     * @brief 由实体转换
     * @param category 分类实体
     * @return 响应对象
     */
    public static CategoryResponse of(Category category) {
        return CategoryResponse.builder()
                .id(category.getId())
                .name(category.getName())
                .icon(category.getIcon())
                .sort(category.getSort())
                .build();
    }
}
