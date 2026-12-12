package com.zhj.cloud.product.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * @brief 上架/下架请求
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
public class ProductStatusRequest {

    @NotBlank(message = "状态不能为空")
    @Pattern(regexp = "ON_SALE|OFF_SHELF", message = "状态只能为 ON_SALE 或 OFF_SHELF")
    private String status;
}
