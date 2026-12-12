package com.zhj.cloud.wallet.dto;

import com.zhj.cloud.wallet.entity.WalletLog;
import com.zhj.cloud.wallet.enums.WalletType;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * @brief 资金流水响应
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@Builder
public class WalletLogResponse {

    private Long id;
    private String type;
    private String typeText;
    private BigDecimal amount;
    private BigDecimal balanceAfter;
    private String bizType;
    private Long bizId;
    private String remark;
    private LocalDateTime createTime;

    /**
     * @brief 由实体转换
     * @param log 流水分页实体
     * @return 响应对象
     */
    public static WalletLogResponse of(WalletLog log) {
        String typeText;
        try {
            typeText = WalletType.valueOf(log.getType()).getDescription();
        } catch (IllegalArgumentException ex) {
            typeText = log.getType();
        }
        return WalletLogResponse.builder()
                .id(log.getId())
                .type(log.getType())
                .typeText(typeText)
                .amount(log.getAmount())
                .balanceAfter(log.getBalanceAfter())
                .bizType(log.getBizType())
                .bizId(log.getBizId())
                .remark(log.getRemark())
                .createTime(log.getCreateTime())
                .build();
    }
}
