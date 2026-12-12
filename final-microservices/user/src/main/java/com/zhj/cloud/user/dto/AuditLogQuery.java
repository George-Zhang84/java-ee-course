package com.zhj.cloud.user.dto;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * @brief 审计日志查询条件
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
public class AuditLogQuery {

    /** @brief 业务模块 */
    private String module;

    /** @brief 操作人 */
    private String username;

    /** @brief 起始日期（含） */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;

    /** @brief 结束日期（含） */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;

    private Integer page = 1;

    private Integer size = 10;
}
