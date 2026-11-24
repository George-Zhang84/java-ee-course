package com.zhj.newshub.crawler;

import com.zhj.newshub.config.NewsHubProperties;
import com.zhj.newshub.entity.NewsSource;
import com.zhj.newshub.mapper.CrawlTaskMapper;
import com.zhj.newshub.mapper.NewsSourceMapper;
import com.zhj.newshub.service.CrawlTaskService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 启动恢复：
 * <ol>
 *   <li>上次进程被强杀时 RUNNING 任务会永远卡住，启动时标记为 STOPPED，允许续爬；</li>
 *   <li>可选地自动跑一轮增量（默认关闭，避免开发时启动即抓取）。</li>
 * </ol>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CrawlRecovery {

    private final CrawlTaskMapper taskMapper;
    private final NewsSourceMapper sourceMapper;
    private final CrawlTaskService taskService;
    private final NewsHubProperties properties;

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        int stopped = taskMapper.markRunningAsStopped("应用重启导致任务中断，可断点续爬", now);
        int pending = taskMapper.markPendingAsStopped("应用重启导致任务未启动，可重新发起或续爬", now);
        if (stopped > 0 || pending > 0) {
            log.warn("检测到中断任务：RUNNING={} PENDING={}，已标记为 STOPPED", stopped, pending);
        }
        if (!properties.getCrawl().isAutoStart()) {
            return;
        }
        List<NewsSource> sources = sourceMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<NewsSource>()
                        .eq(NewsSource::getEnabled, 1)
                        .orderByAsc(NewsSource::getSortOrder));
        for (NewsSource source : sources) {
            try {
                taskService.startScheduled(source.getId(),
                        properties.getCrawl().getDefaultMaxPages(), "启动自动抓取");
            } catch (Exception e) {
                log.warn("启动自动抓取失败 source={} msg={}", source.getName(), e.getMessage());
            }
        }
    }
}
