package com.zhj.cloud.notify.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhj.cloud.common.exception.BizException;
import com.zhj.cloud.common.result.PageResult;
import com.zhj.cloud.common.result.ResultCode;
import com.zhj.cloud.common.security.UserContext;
import com.zhj.cloud.notify.dto.NotificationResponse;
import com.zhj.cloud.notify.dto.NotifyCommand;
import com.zhj.cloud.notify.entity.Notification;
import com.zhj.cloud.notify.mapper.ConsumedEventMapper;
import com.zhj.cloud.notify.mapper.NotificationMapper;
import com.zhj.cloud.notify.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * @brief 通知服务实现
 *
 * <p>消费端做三件事：<b>去重</b>（consumed_event 唯一索引）、<b>落库</b>（notification 表）、
 * <b>按人查询</b>（所有查询都带 user_id 条件，不存在读别人消息的路径）。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private static final int READ_FLAG_UNREAD = 0;

    private final NotificationMapper notificationMapper;

    private final ConsumedEventMapper consumedEventMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean consume(NotifyCommand command) {
        int inserted = consumedEventMapper.tryConsume(command.getEventId(), command.getType());
        if (inserted == 0) {
            log.debug("重复事件已忽略 eventId={}", command.getEventId());
            return false;
        }
        Notification notification = new Notification();
        notification.setUserId(command.getUserId());
        notification.setType(command.getType() == null ? "SYSTEM" : command.getType());
        notification.setTitle(command.getTitle());
        notification.setContent(command.getContent());
        notification.setBizId(command.getBizId());
        notification.setReadFlag(READ_FLAG_UNREAD);
        notification.setCreateTime(LocalDateTime.now());
        notificationMapper.insert(notification);
        log.info("通知落库 userId={} type={} title={}", command.getUserId(),
                notification.getType(), notification.getTitle());
        return true;
    }

    @Override
    public PageResult<NotificationResponse> page(int page, int size) {
        Long userId = requireUserId();
        int pageNo = Math.max(page, 1);
        int pageSize = Math.min(Math.max(size, 1), 50);
        Page<Notification> result = notificationMapper.selectPage(new Page<>(pageNo, pageSize),
                Wrappers.<Notification>lambdaQuery()
                        .eq(Notification::getUserId, userId)
                        .orderByDesc(Notification::getCreateTime));
        List<NotificationResponse> records = result.getRecords().stream().map(this::toResponse).toList();
        return PageResult.of(records, result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    public long unreadCount() {
        Long userId = requireUserId();
        Long count = notificationMapper.selectCount(Wrappers.<Notification>lambdaQuery()
                .eq(Notification::getUserId, userId)
                .eq(Notification::getReadFlag, READ_FLAG_UNREAD));
        return count == null ? 0L : count;
    }

    @Override
    public List<NotificationResponse> latestUnread(int limit) {
        Long userId = requireUserId();
        int size = Math.min(Math.max(limit, 1), 20);
        Page<Notification> result = notificationMapper.selectPage(new Page<>(1, size),
                Wrappers.<Notification>lambdaQuery()
                        .eq(Notification::getUserId, userId)
                        .eq(Notification::getReadFlag, READ_FLAG_UNREAD)
                        .orderByDesc(Notification::getCreateTime));
        return result.getRecords().stream().map(this::toResponse).toList();
    }

    @Override
    public void markRead(Long id) {
        Long userId = requireUserId();
        notificationMapper.markRead(id, userId);
    }

    @Override
    public void markAllRead() {
        Long userId = requireUserId();
        notificationMapper.markAllRead(userId);
    }

    /**
     * @brief 实体转响应
     * @param notification 通知
     * @return 响应
     */
    private NotificationResponse toResponse(Notification notification) {
        return NotificationResponse.builder()
                .id(notification.getId())
                .type(notification.getType())
                .title(notification.getTitle())
                .content(notification.getContent())
                .bizId(notification.getBizId())
                .readFlag(notification.getReadFlag())
                .createTime(notification.getCreateTime())
                .build();
    }

    /**
     * @brief 取当前用户 id
     * @return 用户 id
     */
    private Long requireUserId() {
        Long userId = UserContext.userId();
        if (userId == null) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        return userId;
    }
}
