package com.zhj.cloud.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * @brief 登录日志实体（user_db.login_log）
 *
 * 每次登录尝试（成功或失败）都落一条，既是审计证据，也是"失败 5 次锁定"的
 * 持久化依据（计数本身走 Redis，日志用于事后追溯）。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@TableName("login_log")
public class LoginLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String username;

    private String ip;

    private String userAgent;

    /** @brief 1 成功 0 失败 */
    private Integer success;

    /** @brief 结果说明 */
    private String msg;

    private LocalDateTime createTime;
}
