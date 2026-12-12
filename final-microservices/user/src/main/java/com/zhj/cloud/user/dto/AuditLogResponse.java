package com.zhj.cloud.user.dto;

import com.zhj.cloud.user.entity.AuditLog;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * @brief 审计日志响应
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@Builder
public class AuditLogResponse {

    private Long id;
    private Long userId;
    private String username;
    private String module;
    private String action;
    private String method;
    private String uri;
    private String ip;
    private String params;
    private String result;
    private Integer costMs;
    private LocalDateTime createTime;

    /**
     * @brief 由实体转换
     * @param log 审计实体
     * @return 响应对象
     */
    public static AuditLogResponse of(AuditLog log) {
        return AuditLogResponse.builder()
                .id(log.getId())
                .userId(log.getUserId())
                .username(log.getUsername())
                .module(log.getModule())
                .action(log.getAction())
                .method(log.getMethod())
                .uri(log.getUri())
                .ip(log.getIp())
                .params(log.getParams())
                .result(log.getResult())
                .costMs(log.getCostMs())
                .createTime(log.getCreateTime())
                .build();
    }
}
