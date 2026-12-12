package com.zhj.cloud.notify.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * @brief 内部通知命令（order 服务的 outbox 投递任务调用）
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
public class NotifyCommand {

    /** @brief 幂等键，必须全局唯一（上游用 outbox eventId + 接收人拼出来） */
    @NotBlank(message = "eventId 不能为空")
    @Size(max = 80, message = "eventId 过长")
    private String eventId;

    @NotNull(message = "接收人不能为空")
    private Long userId;

    /** @brief ORDER / BARGAIN / AUDIT / SYSTEM（库表列为 VARCHAR(16)） */
    @Size(max = 16, message = "通知类型过长")
    private String type;

    @Size(max = 64, message = "标题过长")
    private String title;

    @Size(max = 500, message = "正文过长")
    private String content;

    private Long bizId;
}
