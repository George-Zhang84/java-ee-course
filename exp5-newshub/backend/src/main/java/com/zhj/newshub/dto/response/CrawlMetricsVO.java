package com.zhj.newshub.dto.response;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 抓取流水线实时指标（后台监控页 2 秒轮询）。
 */
@Data
public class CrawlMetricsVO {

    private String generatedAt;
    private long uptimeSeconds;
    private int runningTasks;
    private long newsTotal;
    private long todayNew;
    private long totalFetched;
    private long totalParsed;
    private long totalFailed;
    private long imagesLocalized;
    private int availableProcessors;
    private String osName;
    private String javaVersion;
    private long jvmHeapUsedMb;
    private long jvmHeapMaxMb;
    private double systemCpuLoad;
    private List<PoolMetricVO> pools = new ArrayList<>();
}
