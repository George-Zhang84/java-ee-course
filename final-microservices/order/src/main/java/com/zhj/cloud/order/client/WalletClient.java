package com.zhj.cloud.order.client;

import com.zhj.cloud.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.math.BigDecimal;

/**
 * @brief 钱包服务 Feign 客户端
 *
 * 扣款/入账都必须带幂等键：{@code orderNo:PAY} / {@code orderNo:INCOME} / {@code orderNo:REFUND}。
 * 即使 order 服务因为超时重试，wallet 也只会处理一次。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@FeignClient(name = "trade-wallet")
public interface WalletClient {

    /**
     * @brief 幂等扣款
     * @param request 扣款请求
     * @return 空响应
     */
    @PostMapping("/internal/wallet/deduct")
    Result<Void> deduct(@RequestBody WalletOpCommand request);

    /**
     * @brief 幂等入账
     * @param request 入账请求
     * @return 空响应
     */
    @PostMapping("/internal/wallet/credit")
    Result<Void> credit(@RequestBody WalletOpCommand request);

    /**
     * @brief 内部资金操作命令（与 wallet 服务的 DTO 字段一致）
     */
    @lombok.Data
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    @lombok.Builder
    class WalletOpCommand {
        private Long userId;
        private BigDecimal amount;
        private String type;
        private String bizType;
        private Long bizId;
        private String idemKey;
        private String remark;
    }
}
