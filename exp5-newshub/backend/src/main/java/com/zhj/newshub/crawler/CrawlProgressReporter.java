package com.zhj.newshub.crawler;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.zhj.newshub.entity.CrawlTask;
import com.zhj.newshub.mapper.CrawlTaskMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Collection;

/**
 * 把运行中任务的计数每 2 秒刷回数据库，后台页面即可看到实时进度，
 * 也避免任务异常退出时丢掉全部进度。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CrawlProgressReporter {

    private final CrawlTaskManager taskManager;
    private final CrawlTaskMapper taskMapper;

    @Scheduled(fixedDelayString = "${newshub.crawl.progress-flush-ms:2000}")
    public void flush() {
        Collection<CrawlTaskContext> contexts = taskManager.runningContexts();
        for (CrawlTaskContext context : contexts) {
            try {
                CrawlTask task = context.getTask();
                context.applyCounters(task);
                taskMapper.update(null, Wrappers.<CrawlTask>lambdaUpdate()
                        .eq(CrawlTask::getId, task.getId())
                        .set(CrawlTask::getTotalPages, task.getTotalPages())
                        .set(CrawlTask::getTotalUrls, task.getTotalUrls())
                        .set(CrawlTask::getFetchedCount, task.getFetchedCount())
                        .set(CrawlTask::getParsedCount, task.getParsedCount())
                        .set(CrawlTask::getInsertedCount, task.getInsertedCount())
                        .set(CrawlTask::getUpdatedCount, task.getUpdatedCount())
                        .set(CrawlTask::getSkippedCount, task.getSkippedCount())
                        .set(CrawlTask::getFailedCount, task.getFailedCount())
                        .set(CrawlTask::getImageCount, task.getImageCount())
                        .set(CrawlTask::getCheckpointPage, task.getCheckpointPage()));
            } catch (Exception e) {
                log.warn("刷新任务进度失败 taskId={} msg={}", context.getTask().getId(), e.getMessage());
            }
        }
    }
}
