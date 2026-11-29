package com.zhj.newshub.service;

import com.zhj.newshub.dto.request.ScheduleSaveRequest;
import com.zhj.newshub.dto.response.ScheduleVO;
import com.zhj.newshub.entity.CrawlSchedule;
import com.zhj.newshub.entity.CrawlTask;
import com.zhj.newshub.security.LoginUser;

import java.time.LocalDateTime;
import java.util.List;

public interface CrawlScheduleService {

    List<ScheduleVO> list();

    ScheduleVO update(Long sourceId, ScheduleSaveRequest request);

    CrawlTask runNow(Long sourceId, LoginUser operator);

    List<CrawlSchedule> due(LocalDateTime now);

    /**
     * 任务真正创建成功后才推进 next_run_time，并记录 last_run_time/last_task_id。
     */
    void markStarted(CrawlSchedule schedule, LocalDateTime nextRun, Long taskId);

    /**
     * 未启动任务（例如源停用）：推进 next_run_time，但不伪造 last_run_time。
     */
    void markSkipped(CrawlSchedule schedule, LocalDateTime nextRun, String status);

    /**
     * 启动失败但保留本次到期时间，下一轮扫描会重试。
     */
    void markRetry(CrawlSchedule schedule, String status);

    /**
     * cron 无法计算下一次时间：停用策略，避免每 30 秒重复扫描。
     */
    void disable(CrawlSchedule schedule, String status);

    /**
     * 扫描器每轮开始时同步已启动任务的最终状态，避免界面一直显示“排队中”。
     */
    void refreshLastStatuses();

    LocalDateTime nextRun(String cron, LocalDateTime from);
}
