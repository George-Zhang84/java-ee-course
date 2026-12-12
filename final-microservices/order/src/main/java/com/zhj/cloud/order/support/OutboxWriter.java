package com.zhj.cloud.order.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhj.cloud.order.dto.NotifyEvent;
import com.zhj.cloud.order.entity.BargainOffer;
import com.zhj.cloud.order.entity.Order;
import com.zhj.cloud.order.entity.OutboxMessage;
import com.zhj.cloud.order.mapper.OutboxMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * @brief 本地消息表写入器
 *
 * <p>在业务事务内调用，把"要通知谁、发生什么事"落成一条 PENDING 消息，
 * 再由 {@code OutboxRelayTask} 异步投递。业务与消息同库同事务，
 * 不存在"业务成功、消息丢失"的缝隙。
 *
 * <p><b>为什么用 Spring 的 ObjectMapper</b>：事件体里可能出现 {@code LocalDateTime}，
 * Jackson 默认不认识 Java 8 时间类型，必须用它（已注册 JavaTimeModule），
 * 否则序列化抛异常、payload 变成 null，投递时才发现消息是空的。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxWriter {

    private final OutboxMapper outboxMapper;

    private final ObjectMapper objectMapper;

    /**
     * @brief 写入订单事件
     * @param eventType 事件类型
     * @param order 订单
     */
    public void writeOrderEvent(String eventType, Order order) {
        write(eventType, "ORDER", order.getId(), NotifyEvents.orderEvent(eventType, order));
    }

    /**
     * @brief 写入议价事件
     * @param eventType 事件类型
     * @param offer 报价单
     * @param productTitle 商品标题
     * @param orderId 成交订单 id（未成交传 null）
     */
    public void writeBargainEvent(String eventType, BargainOffer offer, String productTitle, Long orderId) {
        write(eventType, "BARGAIN", offer.getId(),
                NotifyEvents.bargainEvent(eventType, offer, productTitle, orderId));
    }

    /**
     * @brief 写入评价事件
     * @param order 订单
     * @param revieweeId 被评价人
     * @param score 评分
     */
    public void writeReviewEvent(Order order, Long revieweeId, int score) {
        write("REVIEW_CREATED", "REVIEW", order.getId(), NotifyEvents.reviewEvent(order, revieweeId, score));
    }

    /**
     * @brief 通用写入
     * @param eventType 事件类型
     * @param bizType 业务类型
     * @param bizId 业务 id
     * @param event 通知事件
     */
    public void write(String eventType, String bizType, Long bizId, NotifyEvent event) {
        OutboxMessage message = new OutboxMessage();
        message.setEventId(UUID.randomUUID().toString().replace("-", ""));
        message.setEventType(eventType);
        message.setBizType(bizType);
        message.setBizId(bizId);
        message.setPayload(toJson(event));
        message.setStatus("PENDING");
        message.setRetryCount(0);
        message.setNextRetryTime(LocalDateTime.now());
        outboxMapper.insert(message);
        log.debug("outbox 写入事件 type={} bizType={} bizId={} eventId={} targets={}",
                eventType, bizType, bizId, message.getEventId(),
                event == null ? 0 : event.targets().size());
    }

    /**
     * @brief 序列化事件体
     * @param event 事件
     * @return JSON，失败返回 null
     */
    private String toJson(NotifyEvent event) {
        try {
            return objectMapper.writeValueAsString(event);
        } catch (Exception ex) {
            log.warn("通知事件序列化失败 eventType={}：{}", event == null ? null : event.eventType(), ex.getMessage());
            return null;
        }
    }
}
