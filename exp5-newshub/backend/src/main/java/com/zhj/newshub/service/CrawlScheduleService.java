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
     * 启动前先把 nextRunTime 推进，避免调度器重复触发。
     */
    void advance(CrawlSchedule schedule, LocalDateTime nextRun, String status);

    void markResult(CrawlSchedule schedule, Long taskId, String status);

    /**
     * 扫描器每轮开始时同步已启动任务的最终状态，避免界面一直显示“排队中”。
     */
    void refreshLastStatuses();

    LocalDateTime nextRun(String cron, LocalDateTime from);
}
