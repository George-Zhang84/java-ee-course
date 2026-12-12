package com.zhj.cloud.wallet.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

/**
 * @brief 钱包概览
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@Builder
public class WalletResponse {

    private BigDecimal balance;

    private BigDecimal totalIncome;

    private BigDecimal totalExpense;
}
