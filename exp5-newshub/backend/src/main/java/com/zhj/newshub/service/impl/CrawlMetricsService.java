package com.zhj.newshub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhj.newshub.crawler.CrawlMetrics;
import com.zhj.newshub.crawler.CrawlTaskManager;
import com.zhj.newshub.crawler.PoolMetricsRegistry;
import com.zhj.newshub.dto.response.CrawlMetricsVO;
import com.zhj.newshub.dto.response.PoolMetricVO;
import com.zhj.newshub.entity.News;
import com.zhj.newshub.mapper.NewsMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import java.lang.management.ManagementFactory;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * 线程池与 JVM 实时指标，后台监控页 2 秒轮询一次。
 *
 * <p>同时通过 Actuator 暴露在 /actuator/metrics 与 /actuator/prometheus，
 * 可以接 Prometheus + Grafana 做长期观测。
 */
@Service
@RequiredArgsConstructor
public class CrawlMetricsService {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final CrawlMetrics crawlMetrics;
    private final CrawlTaskManager taskManager;
    private final PoolMetricsRegistry poolMetricsRegistry;
    private final NewsMapper newsMapper;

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

    public CrawlMetricsVO snapshot() {
        CrawlMetricsVO vo = new CrawlMetricsVO();
        vo.setGeneratedAt(LocalDateTime.now().format(TIME));
        vo.setUptimeSeconds(crawlMetrics.getUptimeSeconds());
        vo.setRunningTasks(taskManager.runningCount());
        vo.setTotalFetched(crawlMetrics.getFetched());
        vo.setTotalParsed(crawlMetrics.getParsed());
        vo.setTotalFailed(crawlMetrics.getFailed());
        vo.setImagesLocalized(crawlMetrics.getImages());
        vo.setAvailableProcessors(Runtime.getRuntime().availableProcessors());
        vo.setOsName(System.getProperty("os.name") + " " + System.getProperty("os.arch"));
        vo.setJavaVersion(System.getProperty("java.version"));

        Runtime runtime = Runtime.getRuntime();
        vo.setJvmHeapUsedMb((runtime.totalMemory() - runtime.freeMemory()) / 1024 / 1024);
        vo.setJvmHeapMaxMb(runtime.maxMemory() / 1024 / 1024);
        vo.setSystemCpuLoad(readCpuLoad());

        vo.setNewsTotal(count(newsMapper.selectCount(
                new LambdaQueryWrapper<News>().eq(News::getStatus, 1))));
        vo.setTodayNew(count(newsMapper.selectCount(
                new LambdaQueryWrapper<News>().eq(News::getStatus, 1)
                        .ge(News::getCreatedAt, LocalDate.now().atStartOfDay()))));

        List<PoolMetricVO> pools = new ArrayList<>();
        pools.add(pool("list", "列表抓取", listExecutor));
        pools.add(pool("fetch", "详情抓取", fetchExecutor));
        pools.add(pool("parse", "解析入库", parseExecutor));
        pools.add(pool("image", "图片本地化", imageExecutor));
        pools.add(pool("task", "任务编排", taskExecutor));
        vo.setPools(pools);
        return vo;
    }

    private PoolMetricVO pool(String key, String name, ThreadPoolTaskExecutor executor) {
        ThreadPoolExecutor pool = executor.getThreadPoolExecutor();
        PoolMetricVO vo = new PoolMetricVO();
        vo.setKey(key);
        vo.setName(name);
        vo.setCoreSize(pool.getCorePoolSize());
        vo.setMaxSize(pool.getMaximumPoolSize());
        vo.setPoolSize(pool.getPoolSize());
        vo.setActiveCount(pool.getActiveCount());
        vo.setQueueSize(pool.getQueue().size());
        vo.setQueueCapacity(pool.getQueue().size() + pool.getQueue().remainingCapacity());
        vo.setCompletedTaskCount(pool.getCompletedTaskCount());
        vo.setLargestPoolSize(pool.getLargestPoolSize());
        vo.setRejectedCount(poolMetricsRegistry.rejected(key));
        int activePercent = pool.getMaximumPoolSize() == 0 ? 0
                : (int) Math.round(pool.getActiveCount() * 100.0 / pool.getMaximumPoolSize());
        int queuePercent = vo.getQueueCapacity() == 0 ? 0
                : (int) Math.round(vo.getQueueSize() * 100.0 / vo.getQueueCapacity());
        vo.setUsagePercent(Math.min(100, Math.max(activePercent, queuePercent)));
        return vo;
    }

    private double readCpuLoad() {
        try {
            java.lang.management.OperatingSystemMXBean bean = ManagementFactory.getOperatingSystemMXBean();
            if (bean instanceof com.sun.management.OperatingSystemMXBean os) {
                double load = os.getCpuLoad();
                if (load >= 0) {
                    return Math.round(load * 1000) / 10.0;
                }
            }
            double average = bean.getSystemLoadAverage();
            if (average >= 0) {
                return Math.round(average * 1000) / 10.0;
            }
        } catch (Exception ignored) {
            // 某些 JVM 不支持
        }
        return 0;
    }

    private long count(Long value) {
        return value == null ? 0 : value;
    }
}
