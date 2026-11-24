package com.zhj.newshub.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("crawl_task")
public class CrawlTask {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String taskNo;
    private Long sourceId;
    private String sourceName;
    private Long categoryId;
    /** FULL / INCREMENTAL / RETRY */
    private String mode;
    /** MANUAL / SCHEDULED / RESUME */
    private String triggerType;
    /** PENDING / RUNNING / SUCCESS / PARTIAL / FAILED / CANCELED / STOPPED */
    private String status;
    private Integer maxPages;
    private Integer totalPages;
    private Integer totalUrls;
    private Integer fetchedCount;
    private Integer parsedCount;
    private Integer insertedCount;
    private Integer updatedCount;
    private Integer skippedCount;
    private Integer failedCount;
    private Integer imageCount;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Long durationMs;
    private Integer checkpointPage;
    private Long retryOfTaskId;
    private Long operatorId;
    private String operatorName;
    private String errorMsg;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
