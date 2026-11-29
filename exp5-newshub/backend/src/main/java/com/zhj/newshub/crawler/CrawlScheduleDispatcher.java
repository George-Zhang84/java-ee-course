package com.zhj.newshub.crawler;

import com.zhj.newshub.common.BizException;
import com.zhj.newshub.entity.CrawlSchedule;
import com.zhj.newshub.entity.CrawlTask;
import com.zhj.newshub.entity.NewsSource;
import com.zhj.newshub.mapper.NewsSourceMapper;
import com.zhj.newshub.service.CrawlScheduleService;
import com.zhj.newshub.service.CrawlTaskService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 定时任务扫描器。
 *
 * <p>每 30 秒扫描一次 crawl_schedule 中“已到期”的策略，先推进 next_run_time，
 * 再启动增量任务。用“扫描 + 到期时间”而不是动态注册 cron，应用重启后不会丢计划。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CrawlScheduleDispatcher {

    private final CrawlScheduleService scheduleService;
    private final CrawlTaskService taskService;
    private final NewsSourceMapper sourceMapper;

    @Scheduled(fixedDelayString = "${newshub.schedule.scan-ms:30000}")
    public void scan() {
        scheduleService.refreshLastStatuses();
        LocalDateTime now = LocalDateTime.now();
        List<CrawlSchedule> due = scheduleService.due(now);
        for (CrawlSchedule schedule : due) {
            LocalDateTime next;
            try {
                next = scheduleService.nextRun(schedule.getCron(), now);
            } catch (BizException e) {
                scheduleService.advance(schedule, null, "INVALID_CRON");
                log.warn("定时策略 cron 非法 scheduleId={} cron={}", schedule.getId(), schedule.getCron());
                continue;
            }
            try {
                if (next == null) {
                    scheduleService.advance(schedule, null, "INVALID_CRON");
                    log.warn("定时策略没有下一次执行时间 scheduleId={} cron={}", schedule.getId(), schedule.getCron());
                    continue;
                }
                NewsSource source = sourceMapper.selectById(schedule.getSourceId());
                if (source == null || source.getEnabled() == null || source.getEnabled() != 1) {
                    scheduleService.advance(schedule, next, "SOURCE_DISABLED");
                    log.info("跳过定时任务：新闻源不存在或已停用 sourceId={}", schedule.getSourceId());
                    continue;
                }

                // 先推进时间再启动，避免扫描器在任务启动期间重复触发
                scheduleService.advance(schedule, next, CrawlStatus.TASK_PENDING);
                CrawlTask task = taskService.startScheduled(source.getId(),
                        schedule.getMaxPages() == null ? 3 : schedule.getMaxPages(), "定时任务");
                scheduleService.markResult(schedule, task.getId(), CrawlStatus.TASK_PENDING);
                log.info("定时任务已创建 scheduleId={} source={} taskId={} next={}",
                        schedule.getId(), source.getName(), task.getId(), next);
            } catch (BizException e) {
                scheduleService.markResult(schedule, null, "SKIPPED");
                log.warn("定时任务未启动 scheduleId={} reason={}", schedule.getId(), e.getMessage());
            } catch (Exception e) {
                scheduleService.markResult(schedule, null, "FAILED");
                log.error("定时任务异常 scheduleId={}", schedule.getId(), e);
            }
        }
    }
}
