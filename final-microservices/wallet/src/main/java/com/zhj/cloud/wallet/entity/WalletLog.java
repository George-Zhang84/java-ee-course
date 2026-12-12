package com.zhj.cloud.wallet.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * @brief 资金流水（wallet_db.wallet_log）
 *
 * 每次余额变动都写一条，{@code balanceAfter} 记录变动后余额，供对账。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@TableName("wallet_log")
public class WalletLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    /** @brief RECHARGE / PAY / INCOME / REFUND */
    private String type;

    /** @brief 正数收入，负数支出 */
    private BigDecimal amount;

    private BigDecimal balanceAfter;

    private String bizType;

    private Long bizId;

    private String remark;

    private LocalDateTime createTime;
}
