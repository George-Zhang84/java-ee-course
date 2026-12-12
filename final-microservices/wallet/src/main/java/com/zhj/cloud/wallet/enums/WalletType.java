package com.zhj.cloud.wallet.enums;

/**
 * @brief 流水类型
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public enum WalletType {

    /** @brief 充值 */
    RECHARGE("充值"),

    /** @brief 买家支付订单 */
    PAY("支付"),

    /** @brief 卖家入账 */
    INCOME("卖家入账"),

    /** @brief 退款 */
    REFUND("退款");

    private final String description;

    WalletType(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
