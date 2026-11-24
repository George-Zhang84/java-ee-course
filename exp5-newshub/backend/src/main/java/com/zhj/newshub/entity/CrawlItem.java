package com.zhj.newshub.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("crawl_item")
public class CrawlItem {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long taskId;
    private Long sourceId;
    private Integer pageNo;
    private String url;
    private String urlMd5;
    private String titleGuess;
    /** PENDING / FETCHING / PARSING / SUCCESS / SKIPPED / FAILED */
    private String status;
    private Integer retryCount;
    private Integer httpStatus;
    private String errorMsg;
    private Long durationMs;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime finishedAt;
}
