package com.zhj.cloud.notify.service;

import com.zhj.cloud.common.result.PageResult;
import com.zhj.cloud.notify.dto.NotificationResponse;
import com.zhj.cloud.notify.dto.NotifyCommand;

import java.util.List;

/**
 * @brief 通知服务
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public interface NotificationService {

    /**
     * @brief 消费一条业务事件（幂等）
     * @param command 通知命令
     * @return true 首次消费，false 重复投递已被忽略
     */
    boolean consume(NotifyCommand command);

    /**
     * @brief 我的通知分页
     * @param page 页码
     * @param size 每页条数
     * @return 分页结果
     */
    PageResult<NotificationResponse> page(int page, int size);

    /**
     * @brief 未读数量
     * @return 未读条数
     */
    long unreadCount();

    /**
     * @brief 最近未读通知
     * @param limit 条数上限
     * @return 通知列表
     */
    List<NotificationResponse> latestUnread(int limit);

    /**
     * @brief 标记单条已读
     * @param id 通知 id
     */
    void markRead(Long id);

    /**
     * @brief 全部标记已读
     */
    void markAllRead();
}
