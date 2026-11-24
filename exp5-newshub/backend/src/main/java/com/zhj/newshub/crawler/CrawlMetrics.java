package com.zhj.newshub.crawler;

import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.LongAdder;

/**
 * 进程级抓取累计指标。计数用 LongAdder，多线程自增比 AtomicLong 更省 CAS。
 */
@Component
public class CrawlMetrics {

    private final LongAdder fetched = new LongAdder();
    private final LongAdder parsed = new LongAdder();
    private final LongAdder failed = new LongAdder();
    private final LongAdder images = new LongAdder();
    private final long startedAt = System.currentTimeMillis();

    public void incFetched() {
        fetched.increment();
    }

    public void incParsed() {
        parsed.increment();
    }

    public void incFailed() {
        failed.increment();
    }

    public void incImages(int count) {
        if (count > 0) {
            images.add(count);
        }
    }

    public long getFetched() {
        return fetched.sum();
    }

    public long getParsed() {
        return parsed.sum();
    }

    public long getFailed() {
        return failed.sum();
    }

    public long getImages() {
        return images.sum();
    }

    public long getUptimeSeconds() {
        return (System.currentTimeMillis() - startedAt) / 1000;
    }
}
