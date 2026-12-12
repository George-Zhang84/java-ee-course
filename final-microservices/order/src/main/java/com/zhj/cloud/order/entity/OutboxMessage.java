package com.zhj.cloud.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * @brief 本地消息表实体（order_db.outbox_message）
 *
 * 与业务写在同一事务里落库，再由定时任务投递；投递成功标记 SENT，失败按指数退避重试。
 * 这样"订单已支付"与"通知已发出"之间不会出现"业务成功、消息丢失"的缝隙。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@TableName("outbox_message")
public class OutboxMessage {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** @brief 事件 id，消费端用它做幂等 */
    private String eventId;

    /** @brief 事件类型：ORDER_CREATED / ORDER_PAID / ORDER_CANCELLED ... */
    private String eventType;

    private String bizType;

    private Long bizId;

    /** @brief 事件体（JSON） */
    private String payload;

    /** @brief PENDING / SENT / FAILED */
    private String status;

    private Integer retryCount;

    private LocalDateTime nextRetryTime;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
