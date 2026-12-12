package com.zhj.cloud.order.task;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.order.client.NotifyClient;
import com.zhj.cloud.order.dto.NotifyEvent;
import com.zhj.cloud.order.dto.NotifyTarget;
import com.zhj.cloud.order.entity.OutboxMessage;
import com.zhj.cloud.order.mapper.OutboxMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * @brief 本地消息表投递任务（可靠事件最终一致性的"执行者"）
 *
 * <p>每 15 秒扫描一次 PENDING 消息并投递到 notify 服务。失败按指数退避
 * （15s / 30s / 60s …）重试，超过 5 次置 FAILED 等待人工处理。
 *
 * <p><b>为什么这不算"消息队列"却也能保证不丢</b>：消息与业务在一个数据库事务里落库，
 * 投递只是"把已落库的事实搬出去"。进程崩溃、notify 短暂不可用都只会导致延迟，
 * 不会导致消息消失——重启后扫描任务会继续把 PENDING 投完。
 *
 * <p><b>多实例</b>：投递前用条件更新抢占租约（{@link OutboxMapper#claim}），
 * 抢不到的实例跳过该条；持有者崩溃时租约到期后可被重新抢占。
 *
 * <p><b>幂等</b>：每次投递带 {@code eventId:userId} 作为幂等键，
 * notify 侧用唯一索引裁决，重复投递只会被忽略。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxRelayTask {

    /** @brief 单批处理条数，避免一次拉太多 */
    private static final int BATCH_SIZE = 20;

    /** @brief 最大重试次数 */
    private static final int MAX_RETRY = 5;

    /** @brief 抢占租约时长（秒），须明显大于单条投递耗时 */
    private static final long LEASE_SECONDS = 60L;

    private final OutboxMapper outboxMapper;

    private final NotifyClient notifyClient;

    private final ObjectMapper objectMapper;

    /**
     * @brief 定时投递
     */
    @Scheduled(fixedDelayString = "${trade.order.outbox-scan-ms:15000}", initialDelay = 10000)
    public void relay() {
        LocalDateTime now = LocalDateTime.now();
        List<OutboxMessage> messages = outboxMapper.findPending(now, BATCH_SIZE);
        if (messages.isEmpty()) {
            return;
        }
        for (OutboxMessage message : messages) {
            // 先抢租约再投递：多实例部署时同一条消息只会由一个实例处理
            if (outboxMapper.claim(message.getId(), now, now.plusSeconds(LEASE_SECONDS)) == 0) {
                continue;
            }
            try {
                deliver(message);
                outboxMapper.markSent(message.getId());
            } catch (Exception ex) {
                int retry = (message.getRetryCount() == null ? 0 : message.getRetryCount()) + 1;
                boolean failed = retry >= MAX_RETRY;
                // 第 1 次失败后等 15s，之后 30s、60s、120s（2^(n-1) × 15s）
                long backoffSeconds = (1L << (retry - 1)) * 15L;
                outboxMapper.markRetry(message.getId(), retry,
                        LocalDateTime.now().plusSeconds(backoffSeconds), failed ? "FAILED" : "PENDING");
                log.warn("outbox 投递失败 eventId={} type={} retry={} failed={}：{}",
                        message.getEventId(), message.getEventType(), retry, failed, ex.getMessage());
            }
        }
    }

    /**
     * @brief 投递单条消息：把 payload 里的每个目标逐条推给 notify
     * @param message 消息
     */
    private void deliver(OutboxMessage message) throws Exception {
        if (message.getPayload() == null || message.getPayload().isBlank()) {
            // 老数据或序列化失败：没有可投递内容，直接视为已处理，避免无限重试
            log.warn("[outbox] 事件无 payload，跳过 eventId={} type={}",
                    message.getEventId(), message.getEventType());
            return;
        }
        NotifyEvent event = objectMapper.readValue(message.getPayload(), NotifyEvent.class);
        if (event.targets() == null || event.targets().isEmpty()) {
            return;
        }
        for (NotifyTarget target : event.targets()) {
            NotifyClient.NotifyCommand command = NotifyClient.NotifyCommand.builder()
                    .eventId(message.getEventId() + ":" + target.userId())
                    .userId(target.userId())
                    .type(target.type())
                    .title(target.title())
                    .content(target.content())
                    .bizId(event.bizId())
                    .build();
            Result<Map<String, Object>> result = notifyClient.send(command);
            if (result == null || !result.isSuccess()) {
                // 抛出让外层记录重试次数，而不是静默吞掉
                throw new IllegalStateException("notify 返回失败：" + (result == null ? "null" : result.getMessage()));
            }
            Object duplicated = result.getData() == null ? null : result.getData().get("duplicated");
            if (Boolean.TRUE.equals(duplicated)) {
                log.debug("[outbox] 重复投递被忽略 eventId={} userId={}", command.getEventId(), target.userId());
            }
        }
        log.info("[outbox] 投递成功 eventId={} type={} targets={}",
                message.getEventId(), message.getEventType(), event.targets().size());
    }
}
