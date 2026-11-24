package com.zhj.newshub.config;

import com.zhj.newshub.crawler.PoolMetricsRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;


/**
 * 抓取流水线的线程池配置。
 *
 * <p>为什么不用 {@code Executors.newFixedThreadPool}：
 * 它的队列是无界的，流量突增时只会无限堆积内存，最终 OOM。
 * 这里每个池都显式指定 core/max/queue 和拒绝策略，并用 CallerRunsPolicy
 * 形成反压：池满时让提交者自己执行，生产端自然变慢。
 *
 * <p>池分工：
 * <ul>
 *   <li>list：抓列表页（轻量，IO）；</li>
 *   <li>fetch：抓详情页（IO 密集）；</li>
 *   <li>parse：解析 + 入库 + 图片调度（CPU 密集，按核数）；</li>
 *   <li>image：图片下载与压缩（IO + CPU）；</li>
 *   <li>task：任务编排线程，避免阻塞 Web 请求线程。</li>
 * </ul>
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class CrawlExecutorConfig {

    private final NewsHubProperties properties;
    private final PoolMetricsRegistry poolMetricsRegistry;

    @Bean("crawlListExecutor")
    public ThreadPoolTaskExecutor crawlListExecutor() {
        return build("list", "crawl-list-", properties.getCrawl().getPools().getList());
    }

    @Bean("crawlFetchExecutor")
    public ThreadPoolTaskExecutor crawlFetchExecutor() {
        return build("fetch", "crawl-fetch-", properties.getCrawl().getPools().getFetch());
    }

    @Bean("crawlParseExecutor")
    public ThreadPoolTaskExecutor crawlParseExecutor() {
        NewsHubProperties.Pool configured = properties.getCrawl().getPools().getParse();
        int cpu = Math.max(2, Runtime.getRuntime().availableProcessors());
        int core = configured.getCoreSize() > 0 ? configured.getCoreSize() : cpu;
        int max = configured.getMaxSize() > 0 ? configured.getMaxSize() : Math.max(core, cpu * 2);
        return build("parse", "crawl-parse-", new NewsHubProperties.Pool(core, max, configured.getQueueCapacity()));
    }

    @Bean("crawlImageExecutor")
    public ThreadPoolTaskExecutor crawlImageExecutor() {
        return build("image", "crawl-image-", properties.getCrawl().getPools().getImage());
    }

    @Bean("crawlTaskExecutor")
    public ThreadPoolTaskExecutor crawlTaskExecutor() {
        return build("task", "crawl-task-", properties.getCrawl().getPools().getTask());
    }

    @Bean("taskScheduler")
    public ThreadPoolTaskScheduler taskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(2);
        scheduler.setThreadNamePrefix("news-sched-");
        scheduler.setErrorHandler(t -> log.error("定时任务执行失败", t));
        scheduler.setWaitForTasksToCompleteOnShutdown(true);
        scheduler.setAwaitTerminationSeconds(10);
        return scheduler;
    }

    private ThreadPoolTaskExecutor build(String key, String prefix, NewsHubProperties.Pool pool) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(pool.getCoreSize());
        executor.setMaxPoolSize(Math.max(pool.getCoreSize(), pool.getMaxSize()));
        executor.setQueueCapacity(pool.getQueueCapacity());
        executor.setKeepAliveSeconds(60);
        executor.setThreadNamePrefix(prefix);
        executor.setTaskDecorator(new MdcTaskDecorator());
        executor.setRejectedExecutionHandler(new CountingCallerRunsPolicy(key, poolMetricsRegistry));
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(20);
        executor.setAllowCoreThreadTimeOut(false);
        return executor;
    }
}
