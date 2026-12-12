package com.zhj.cloud.product.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * @brief 发布商品请求
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
public class ProductCreateRequest {

    @NotBlank(message = "标题不能为空")
    @Size(max = 64, message = "标题最长 64 个字符")
    private String title;

    @NotNull(message = "分类不能为空")
    private Long categoryId;

    @NotNull(message = "价格不能为空")
    @DecimalMin(value = "0.01", message = "价格必须大于 0")
    private BigDecimal price;

    /** @brief 底价（可选），仅用于议价自动成交判断 */
    @DecimalMin(value = "0.01", message = "底价必须大于 0")
    private BigDecimal minPrice;

    private Integer allowBargain = 1;

    private String conditionLevel = "99新";

    @Size(max = 64, message = "交易地点最长 64 个字符")
    private String location;

    @Size(max = 1000, message = "描述最长 1000 个字符")
    private String description;

    /** @brief 图片 URL 列表（由 file 服务上传后返回） */
    private List<String> images;
}
