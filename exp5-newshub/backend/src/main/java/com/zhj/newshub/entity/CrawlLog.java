package com.zhj.newshub.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("crawl_log")
public class CrawlLog {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long taskId;
    private Long itemId;
    private String level;
    private String stage;
    private String message;
    private String url;
    private Integer httpStatus;
    private Long durationMs;
    private LocalDateTime createdAt;
}
