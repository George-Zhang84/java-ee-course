package com.zhj.cloud.notify.controller;

import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.notify.dto.NotifyCommand;
import com.zhj.cloud.notify.service.NotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * @brief 内部通知接口（仅供 order 服务的 outbox 投递任务调用）
 *
 * <p>网关不转发 {@code /internal/**}，无内部签名的直连请求会被过滤器拒绝。
 * 接口是<b>幂等</b>的：同一 eventId 重复投递返回 {@code duplicated=true}，
 * 调用方可以安全重试，这是"至少一次投递"能落地的前提。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@RestController
@RequestMapping("/internal/notify")
@RequiredArgsConstructor
public class InternalNotifyController {

    private final NotificationService notificationService;

    /**
     * @brief 消费一条通知事件
     * @param command 通知命令
     * @return duplicated 标记
     */
    @PostMapping
    public Result<Map<String, Object>> send(@Valid @RequestBody NotifyCommand command) {
        boolean first = notificationService.consume(command);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("eventId", command.getEventId());
        body.put("duplicated", !first);
        return Result.ok(body);
    }
}
