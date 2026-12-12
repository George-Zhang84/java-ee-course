package com.zhj.cloud.notify.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * @brief 已消费事件记录（notify_db.consumed_event）
 *
 * <p>幂等的"账本"：{@code event_id} 唯一索引决定一条事件只能被消费一次。
 * 上游 outbox 重投时，插入失败（INSERT IGNORE 返回 0 行）即视为重复，直接忽略。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@TableName("consumed_event")
public class ConsumedEvent {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String eventId;

    private String eventType;

    private LocalDateTime createTime;
}
