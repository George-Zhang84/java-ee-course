package com.zhj.newshub.config;

import com.zhj.newshub.crawler.PoolMetricsRegistry;

import java.util.concurrent.RejectedExecutionHandler;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * CallerRunsPolicy + 拒绝计数。
 */
public class CountingCallerRunsPolicy implements RejectedExecutionHandler {

    private final String poolKey;
    private final PoolMetricsRegistry registry;
    private final RejectedExecutionHandler delegate = new ThreadPoolExecutor.CallerRunsPolicy();

    public CountingCallerRunsPolicy(String poolKey, PoolMetricsRegistry registry) {
        this.poolKey = poolKey;
        this.registry = registry;
    }

    @Override
    public void rejectedExecution(Runnable runnable, ThreadPoolExecutor executor) {
        registry.recordRejection(poolKey);
        delegate.rejectedExecution(runnable, executor);
    }
}
