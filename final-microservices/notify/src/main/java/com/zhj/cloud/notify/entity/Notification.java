package com.zhj.cloud.notify.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * @brief 站内通知实体（notify_db.notification）
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@TableName("notification")
public class Notification {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** @brief 接收人 */
    private Long userId;

    /** @brief ORDER / BARGAIN / AUDIT / SYSTEM */
    private String type;

    private String title;

    private String content;

    /** @brief 关联业务 id（订单 id 或报价单 id），前端据此跳转 */
    private Long bizId;

    /** @brief 0 未读 / 1 已读 */
    private Integer readFlag;

    private LocalDateTime createTime;
}
