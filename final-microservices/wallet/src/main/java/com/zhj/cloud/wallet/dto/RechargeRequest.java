package com.zhj.cloud.wallet.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * @brief 充值请求（演示用模拟充值）
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
public class RechargeRequest {

    @NotNull(message = "充值金额不能为空")
    @DecimalMin(value = "0.01", message = "充值金额必须大于 0")
    @DecimalMax(value = "10000.00", message = "单次充值不能超过 10000 元")
    private BigDecimal amount;
}
