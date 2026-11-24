package com.zhj.newshub.crawler;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/**
 * 线程池拒绝次数登记表。CallerRunsPolicy 会把任务退回调用线程，
 * 但框架不暴露拒绝计数，这里按池名自行累计，监控页才能看到真实反压。
 */
@Component
public class PoolMetricsRegistry {

    private final Map<String, LongAdder> rejected = new ConcurrentHashMap<>();

    public void recordRejection(String poolKey) {
        rejected.computeIfAbsent(poolKey, key -> new LongAdder()).increment();
    }

    public long rejected(String poolKey) {
        LongAdder counter = rejected.get(poolKey);
        return counter == null ? 0 : counter.sum();
    }
}
