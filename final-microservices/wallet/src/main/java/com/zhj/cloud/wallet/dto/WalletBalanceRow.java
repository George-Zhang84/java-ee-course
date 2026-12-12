package com.zhj.cloud.wallet.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * @brief 用户余额投影（批量查询用）
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class WalletBalanceRow {

    private Long userId;

    private BigDecimal balance;
}
