package com.zhj.newshub.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ScheduleVO {

    private Long id;
    private Long sourceId;
    private String sourceName;
    private String sourceCode;
    private Long categoryId;
    private String cron;
    private String mode;
    private Integer maxPages;
    private Integer enabled;
    private LocalDateTime lastRunTime;
    private LocalDateTime nextRunTime;
    private Long lastTaskId;
    private String lastStatus;
    /** 当前源是否启用；停用源即使有策略也不会执行 */
    private Boolean sourceEnabled;
}
