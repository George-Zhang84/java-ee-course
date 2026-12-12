package com.zhj.cloud.order.task;

import com.zhj.cloud.order.mapper.OrderMapper;
import com.zhj.cloud.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * @brief 订单超时取消任务
 *
 * <p>未支付订单超过 {@code trade.order.timeout-minutes}（默认 15 分钟）自动取消，
 * 并把商品从 LOCKED 放回 ON_SALE，避免"下单不付款"把商品永久占住。
 *
 * <p>并发安全靠两处条件更新：
 * <ul>
 *   <li>扫出来的 id 在取消前会再读一次状态（用户可能刚好付款）；</li>
 *   <li>{@code markCancelled} 带 {@code AND status='UNPAID'}，与支付形成互斥，
 *       影响行数为 0 就直接跳过，不会把已支付订单误取消。</li>
 * </ul>
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderTimeoutTask {

    /** @brief 单批处理条数 */
    private static final int BATCH_SIZE = 50;

    private final OrderMapper orderMapper;

    private final OrderService orderService;

    /** @brief 未支付超时分钟数 */
    @Value("${trade.order.timeout-minutes:15}")
    private int timeoutMinutes;

    /**
     * @brief 定时扫描超时订单
     */
    @Scheduled(fixedDelayString = "${trade.order.timeout-scan-ms:60000}", initialDelay = 30000)
    public void scan() {
        LocalDateTime deadline = LocalDateTime.now().minusMinutes(timeoutMinutes);
        List<Long> ids = orderMapper.findTimeoutIds(deadline, BATCH_SIZE);
        if (ids.isEmpty()) {
            return;
        }
        log.info("扫描到超时未支付订单 count={} deadline={}", ids.size(), deadline);
        for (Long id : ids) {
            try {
                orderService.cancelByTimeout(id);
            } catch (Exception ex) {
                log.warn("超时取消订单失败 orderId={}：{}", id, ex.getMessage());
            }
        }
    }
}
