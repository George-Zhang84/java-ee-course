package com.zhj.newshub.dto.response;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 前台“抓取动态”页的公开视图：不暴露线程池细节与失败 URL。
 */
@Data
public class CrawlStatusVO {

    private long newsTotal;
    private long sourceCount;
    private long imageCount;
    private long todayNew;
    private long totalViews;
    private int runningTaskCount;
    private double pageQps;
    private double assetQps;
    private int incrementalThreshold;
    private int maxImagesPerArticle;
    private LocalDateTime lastSuccessTime;
    private String lastTaskNo;
    private String lastTaskStatus;
    private List<RecentTask> recentTasks = new ArrayList<>();

    @Data
    public static class RecentTask {
        private Long id;
        private String taskNo;
        private String sourceName;
        private String mode;
        private String status;
        private Integer insertedCount;
        private Integer updatedCount;
        private Integer failedCount;
        private LocalDateTime startTime;
        private LocalDateTime endTime;
        private Long durationMs;
    }
}
