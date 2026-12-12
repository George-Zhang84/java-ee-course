package com.zhj.cloud.user.dto;

import com.zhj.cloud.user.entity.LoginLog;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * @brief 登录日志响应
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@Builder
public class LoginLogResponse {

    private Long id;
    private Long userId;
    private String username;
    private String ip;
    private String userAgent;
    private Integer success;
    private String msg;
    private LocalDateTime createTime;

    /**
     * @brief 由实体转换
     * @param log 登录日志实体
     * @return 响应对象
     */
    public static LoginLogResponse of(LoginLog log) {
        return LoginLogResponse.builder()
                .id(log.getId())
                .userId(log.getUserId())
                .username(log.getUsername())
                .ip(log.getIp())
                .userAgent(log.getUserAgent())
                .success(log.getSuccess())
                .msg(log.getMsg())
                .createTime(log.getCreateTime())
                .build();
    }
}
