package com.zhj.newshub.crawler;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhj.newshub.config.NewsHubProperties;
import com.zhj.newshub.entity.NewsSource;
import com.zhj.newshub.mapper.NewsSourceMapper;
import com.zhj.newshub.service.CrawlTaskService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 定时增量抓取。默认关闭，配置 newshub.scheduler.enabled=true 后
 * 每天凌晨按 cron 对启用的源跑一轮增量。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CrawlScheduler {

    private final NewsHubProperties properties;
    private final NewsSourceMapper sourceMapper;
    private final CrawlTaskService taskService;

    @Scheduled(cron = "${newshub.scheduler.cron:0 0 3 * * ?}")
    public void scheduledIncremental() {
        if (!properties.getScheduler().isEnabled()) {
            return;
        }
        List<NewsSource> sources = sourceMapper.selectList(new LambdaQueryWrapper<NewsSource>()
                .eq(NewsSource::getEnabled, 1)
                .orderByAsc(NewsSource::getSortOrder));
        for (NewsSource source : sources) {
            try {
                taskService.startScheduled(source.getId(), properties.getScheduler().getMaxPages(), "定时任务");
            } catch (Exception e) {
                log.warn("定时抓取启动失败 source={} msg={}", source.getName(), e.getMessage());
            }
        }
    }
}
