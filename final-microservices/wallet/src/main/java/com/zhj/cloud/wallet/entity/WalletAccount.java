package com.zhj.cloud.wallet.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * @brief 钱包账户（wallet_db.wallet_account）
 *
 * 与用户一对一，余额是 B4 从 {@code sys_user.balance} 迁移过来的。
 * 扣款用条件更新 {@code balance >= amount}，余额字段永不为负。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@TableName("wallet_account")
public class WalletAccount {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private BigDecimal balance;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
