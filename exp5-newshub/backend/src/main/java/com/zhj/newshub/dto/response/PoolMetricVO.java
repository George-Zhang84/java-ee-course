package com.zhj.newshub.dto.response;

import lombok.Data;

/**
 * 单个线程池的实时指标。
 */
@Data
public class PoolMetricVO {

    private String key;
    private String name;
    private int coreSize;
    private int maxSize;
    private int poolSize;
    private int activeCount;
    private int queueSize;
    private int queueCapacity;
    private long completedTaskCount;
    private int largestPoolSize;
    private long rejectedCount;
    private int usagePercent;
}
