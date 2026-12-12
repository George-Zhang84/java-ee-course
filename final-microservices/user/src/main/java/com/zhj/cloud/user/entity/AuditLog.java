package com.zhj.cloud.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * @brief 操作审计日志实体（user_db.audit_log）
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@TableName("audit_log")
public class AuditLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String username;

    private String module;

    private String action;

    /** @brief Java 方法签名 */
    private String method;

    private String uri;

    private String ip;

    /** @brief 入参摘要（脱敏、截断） */
    private String params;

    /** @brief SUCCESS / FAIL */
    private String result;

    private Integer costMs;

    private LocalDateTime createTime;
}
