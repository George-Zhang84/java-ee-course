package com.zhj.newshub.crawler;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;

/**
 * 把自定义线程池挂到 Micrometer，Actuator 的 /actuator/metrics 与
 * /actuator/prometheus 就能直接采集，便于接 Prometheus + Grafana。
 */
@Component
@RequiredArgsConstructor
public class CrawlMetricsBinder {

    private final MeterRegistry meterRegistry;

    @Qualifier("crawlListExecutor")
    private final ThreadPoolTaskExecutor listExecutor;
    @Qualifier("crawlFetchExecutor")
    private final ThreadPoolTaskExecutor fetchExecutor;
    @Qualifier("crawlParseExecutor")
    private final ThreadPoolTaskExecutor parseExecutor;
    @Qualifier("crawlImageExecutor")
    private final ThreadPoolTaskExecutor imageExecutor;
    @Qualifier("crawlTaskExecutor")
    private final ThreadPoolTaskExecutor taskExecutor;

    @PostConstruct
    public void bind() {
        bind("list", listExecutor);
        bind("fetch", fetchExecutor);
        bind("parse", parseExecutor);
        bind("image", imageExecutor);
        bind("task", taskExecutor);
    }

    private void bind(String key, ThreadPoolTaskExecutor executor) {
        Gauge.builder("newshub.crawl.pool.active", executor,
                        value -> value.getThreadPoolExecutor().getActiveCount())
                .tag("pool", key).register(meterRegistry);
        Gauge.builder("newshub.crawl.pool.size", executor,
                        value -> value.getThreadPoolExecutor().getPoolSize())
                .tag("pool", key).register(meterRegistry);
        Gauge.builder("newshub.crawl.pool.queue", executor,
                        value -> value.getThreadPoolExecutor().getQueue().size())
                .tag("pool", key).register(meterRegistry);
        Gauge.builder("newshub.crawl.pool.completed", executor,
                        value -> value.getThreadPoolExecutor().getCompletedTaskCount())
                .tag("pool", key).register(meterRegistry);
    }
}
