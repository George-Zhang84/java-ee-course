package com.zhj.cloud.notify.controller;

import com.zhj.cloud.common.result.PageResult;
import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.notify.dto.NotificationResponse;
import com.zhj.cloud.notify.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * @brief 站内通知接口（所有操作都限定在当前用户范围内）
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    /**
     * @brief 通知分页
     * @param page 页码
     * @param size 每页条数
     * @return 分页结果
     */
    @GetMapping
    public Result<PageResult<NotificationResponse>> list(@RequestParam(defaultValue = "1") int page,
                                                         @RequestParam(defaultValue = "10") int size) {
        return Result.ok(notificationService.page(page, size));
    }

    /**
     * @brief 未读数量（顶部铃铛红点）
     * @return {count: n}
     */
    @GetMapping("/unread-count")
    public Result<Map<String, Long>> unreadCount() {
        return Result.ok(Map.of("count", notificationService.unreadCount()));
    }

    /**
     * @brief 最近未读通知（下拉面板）
     * @param limit 条数
     * @return 通知列表
     */
    @GetMapping("/unread")
    public Result<List<NotificationResponse>> unread(@RequestParam(defaultValue = "5") int limit) {
        return Result.ok(notificationService.latestUnread(limit));
    }

    /**
     * @brief 标记单条已读
     * @param id 通知 id
     * @return 空响应
     */
    @PutMapping("/{id}/read")
    public Result<Void> markRead(@PathVariable Long id) {
        notificationService.markRead(id);
        return Result.ok("已标记为已读", null);
    }

    /**
     * @brief 全部标记已读
     * @return 空响应
     */
    @PutMapping("/read-all")
    public Result<Void> markAllRead() {
        notificationService.markAllRead();
        return Result.ok("已全部标记为已读", null);
    }
}
