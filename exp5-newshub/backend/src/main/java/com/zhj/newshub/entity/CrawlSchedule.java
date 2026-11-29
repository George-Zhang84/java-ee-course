package com.zhj.newshub.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 新闻源的定时抓取策略。
 *
 * <p>一个新闻源最多一条策略；next_run_time 由服务端按 cron 计算后落库，
 * 调度器只扫描“已到期”的行，因此应用重启后不会丢失计划。
 */
@Data
@TableName("crawl_schedule")
public class CrawlSchedule {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long sourceId;
    private String cron;
    private String mode;
    private Integer maxPages;
    private Integer enabled;
    private LocalDateTime lastRunTime;
    /** 禁用策略时需要把下次运行时间清空，因此允许更新 null */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime nextRunTime;
    /** 启动失败时需要清空上次任务，因此允许更新 null */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long lastTaskId;
    private String lastStatus;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
