package com.zhj.cloud.order.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * @brief 下单请求
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
public class OrderCreateRequest {

    @NotNull(message = "商品 id 不能为空")
    private Long productId;
}
