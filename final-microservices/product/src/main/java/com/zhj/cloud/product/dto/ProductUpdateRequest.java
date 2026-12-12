package com.zhj.cloud.product.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * @brief 编辑商品请求
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
public class ProductUpdateRequest {

    @NotBlank(message = "标题不能为空")
    @Size(max = 64, message = "标题最长 64 个字符")
    private String title;

    @NotNull(message = "分类不能为空")
    private Long categoryId;

    @NotNull(message = "价格不能为空")
    @DecimalMin(value = "0.01", message = "价格必须大于 0")
    private BigDecimal price;

    @DecimalMin(value = "0.01", message = "底价必须大于 0")
    private BigDecimal minPrice;

    private Integer allowBargain;

    private String conditionLevel;

    @Size(max = 64, message = "交易地点最长 64 个字符")
    private String location;

    @Size(max = 1000, message = "描述最长 1000 个字符")
    private String description;

    private List<String> images;
}
