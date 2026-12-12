package com.zhj.cloud.order.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * @brief 买家出价请求
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
public class OfferCreateRequest {

    @NotNull(message = "商品不能为空")
    private Long productId;

    @NotNull(message = "请填写出价金额")
    @DecimalMin(value = "0.01", message = "出价必须大于 0")
    private BigDecimal offerPrice;

    @Size(max = 255, message = "留言不能超过 255 字")
    private String message;
}
