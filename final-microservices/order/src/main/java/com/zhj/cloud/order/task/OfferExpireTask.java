package com.zhj.cloud.order.task;

import com.zhj.cloud.order.service.BargainService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * @brief 报价单过期任务
 *
 * <p>卖家 24 小时不处理报价，报价自动置为 EXPIRED 并通知双方。
 * 与订单超时任务一样，靠 CAS（{@code WHERE status='PENDING'}）避免与
 * "卖家刚好点了接受"这件事互相覆盖。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OfferExpireTask {

    /** @brief 单批处理条数 */
    private static final int BATCH_SIZE = 50;

    private final BargainService bargainService;

    /**
     * @brief 定时扫描过期报价单
     */
    @Scheduled(fixedDelayString = "${trade.offer.expire-scan-ms:60000}", initialDelay = 45000)
    public void scan() {
        try {
            bargainService.expireDueOffers(BATCH_SIZE);
        } catch (Exception ex) {
            log.warn("报价单过期扫描失败：{}", ex.getMessage());
        }
    }
}
