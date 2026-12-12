package com.zhj.cloud.wallet.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * @brief 内部资金操作请求（供 order 服务调用）
 *
 * {@code idemKey} 由调用方生成且必须全局唯一（建议用 {@code orderNo:PAY} 这类业务键），
 * wallet 服务用它的唯一索引保证"同一笔业务只扣一次钱"。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
public class WalletOpRequest {

    @NotNull(message = "用户 id 不能为空")
    private Long userId;

    @NotNull(message = "金额不能为空")
    @DecimalMin(value = "0.01", message = "金额必须大于 0")
    private BigDecimal amount;

    /** @brief PAY / INCOME / REFUND */
    @NotBlank(message = "流水类型不能为空")
    private String type;

    /** @brief 业务类型，如 ORDER */
    @NotBlank(message = "业务类型不能为空")
    private String bizType;

    /** @brief 业务 id（订单 id） */
    private Long bizId;

    /** @brief 幂等键，全局唯一 */
    @NotBlank(message = "幂等键不能为空")
    private String idemKey;

    private String remark;
}
