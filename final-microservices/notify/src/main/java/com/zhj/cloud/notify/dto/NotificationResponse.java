package com.zhj.cloud.notify.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * @brief 通知响应（字段与实验四完全一致，前端无需改动）
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@Builder
public class NotificationResponse {

    private Long id;

    private String type;

    private String title;

    private String content;

    private Long bizId;

    /** @brief 0 未读 / 1 已读 */
    private Integer readFlag;

    private LocalDateTime createTime;
}
