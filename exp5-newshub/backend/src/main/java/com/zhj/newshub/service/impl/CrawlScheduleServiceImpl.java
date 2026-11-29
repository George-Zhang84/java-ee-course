package com.zhj.newshub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.zhj.newshub.common.BizException;
import com.zhj.newshub.common.ResultCode;
import com.zhj.newshub.config.NewsHubProperties;
import com.zhj.newshub.crawler.CrawlStatus;
import com.zhj.newshub.dto.request.ScheduleSaveRequest;
import com.zhj.newshub.dto.response.ScheduleVO;
import com.zhj.newshub.entity.CrawlSchedule;
import com.zhj.newshub.entity.CrawlTask;
import com.zhj.newshub.entity.NewsSource;
import com.zhj.newshub.mapper.CrawlScheduleMapper;
import com.zhj.newshub.mapper.CrawlTaskMapper;
import com.zhj.newshub.mapper.NewsSourceMapper;
import com.zhj.newshub.security.LoginUser;
import com.zhj.newshub.service.CrawlScheduleService;
import com.zhj.newshub.service.CrawlTaskService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 定时策略：每个新闻源一条，cron 由后台维护。
 *
 * <p>调度采用“扫描到期行”而不是动态注册 @Scheduled：
 * 重启后 next_run_time 仍在数据库，也便于后台展示下一次执行时间。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrawlScheduleServiceImpl implements CrawlScheduleService {

    private static final String DEFAULT_CRON = "0 0 3 * * ?";

    private final CrawlScheduleMapper scheduleMapper;
    private final NewsSourceMapper sourceMapper;
    private final CrawlTaskMapper taskMapper;
    private final CrawlTaskService taskService;
    private final NewsHubProperties properties;

    @Override
    public List<ScheduleVO> list() {
        List<NewsSource> sources = sourceMapper.selectList(new LambdaQueryWrapper<NewsSource>()
                .orderByAsc(NewsSource::getSortOrder)
                .orderByAsc(NewsSource::getId));
        Map<Long, CrawlSchedule> schedules = scheduleMapper.selectList(null).stream()
                .collect(Collectors.toMap(CrawlSchedule::getSourceId, Function.identity(), (a, b) -> a));
        return sources.stream().map(source -> toVO(source, schedules.get(source.getId()))).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ScheduleVO update(Long sourceId, ScheduleSaveRequest request) {
        NewsSource source = requireSource(sourceId);
        String cron = request.getCron().trim();
        validateCron(cron);
        LocalDateTime now = LocalDateTime.now();
        boolean enabled = Boolean.TRUE.equals(request.getEnabled());
        LocalDateTime next = enabled ? nextRun(cron, now) : null;
        if (enabled && next == null) {
            throw new BizException(ResultCode.PARAM_ERROR, "cron 没有下一次执行时间");
        }
        int pages = request.getMaxPages() == null ? defaultPages(source) : request.getMaxPages();
        pages = Math.max(1, Math.min(pages, properties.getCrawl().getHardMaxPages()));

        CrawlSchedule schedule = findBySource(sourceId);
        if (schedule == null) {
            schedule = new CrawlSchedule();
            schedule.setSourceId(sourceId);
            schedule.setMode(CrawlStatus.MODE_INCREMENTAL);
            schedule.setCreatedAt(now);
        }
        schedule.setCron(cron);
        schedule.setMaxPages(pages);
        schedule.setEnabled(enabled ? 1 : 0);
        schedule.setNextRunTime(next);
        schedule.setUpdatedAt(now);
        if (schedule.getId() == null) {
            scheduleMapper.insert(schedule);
        } else {
            scheduleMapper.updateById(schedule);
        }
        return toVO(source, schedule);
    }

    @Override
    public CrawlTask runNow(Long sourceId, LoginUser operator) {
        NewsSource source = requireSource(sourceId);
        CrawlSchedule schedule = findBySource(sourceId);
        int pages = schedule == null ? defaultPages(source) : schedule.getMaxPages();
        CrawlTask task = taskService.startScheduled(sourceId, pages,
                operator == null ? "手动触发" : operator.getUsername());
        LocalDateTime now = LocalDateTime.now();
        if (schedule == null) {
            schedule = new CrawlSchedule();
            schedule.setSourceId(sourceId);
            schedule.setCron(DEFAULT_CRON);
            schedule.setMode(CrawlStatus.MODE_INCREMENTAL);
            schedule.setMaxPages(pages);
            schedule.setEnabled(0);
            schedule.setCreatedAt(now);
            schedule.setLastRunTime(now);
            schedule.setLastTaskId(task.getId());
            schedule.setLastStatus(CrawlStatus.TASK_PENDING);
            scheduleMapper.insert(schedule);
            return task;
        }

        LocalDateTime next = schedule.getEnabled() != null && schedule.getEnabled() == 1
                ? nextRun(schedule.getCron(), now) : schedule.getNextRunTime();
        scheduleMapper.update(null, new LambdaUpdateWrapper<CrawlSchedule>()
                .eq(CrawlSchedule::getId, schedule.getId())
                .set(CrawlSchedule::getLastRunTime, now)
                .set(CrawlSchedule::getLastTaskId, task.getId())
                .set(CrawlSchedule::getLastStatus, CrawlStatus.TASK_PENDING)
                .set(CrawlSchedule::getNextRunTime, next)
                .set(CrawlSchedule::getUpdatedAt, now));
        return task;
    }

    @Override
    public List<CrawlSchedule> due(LocalDateTime now) {
        return scheduleMapper.selectList(new LambdaQueryWrapper<CrawlSchedule>()
                .eq(CrawlSchedule::getEnabled, 1)
                .and(w -> w.isNull(CrawlSchedule::getNextRunTime)
                        .or().le(CrawlSchedule::getNextRunTime, now))
                .orderByAsc(CrawlSchedule::getNextRunTime)
                .last("LIMIT 50"));
    }

    @Override
    public void markStarted(CrawlSchedule schedule, LocalDateTime nextRun, Long taskId) {
        LocalDateTime now = LocalDateTime.now();
        scheduleMapper.update(null, new LambdaUpdateWrapper<CrawlSchedule>()
                .eq(CrawlSchedule::getId, schedule.getId())
                .set(CrawlSchedule::getNextRunTime, nextRun)
                .set(CrawlSchedule::getLastRunTime, now)
                .set(CrawlSchedule::getLastTaskId, taskId)
                .set(CrawlSchedule::getLastStatus, CrawlStatus.TASK_PENDING)
                .set(CrawlSchedule::getUpdatedAt, now));
        schedule.setNextRunTime(nextRun);
        schedule.setLastRunTime(now);
        schedule.setLastTaskId(taskId);
        schedule.setLastStatus(CrawlStatus.TASK_PENDING);
    }

    @Override
    public void markSkipped(CrawlSchedule schedule, LocalDateTime nextRun, String status) {
        LocalDateTime now = LocalDateTime.now();
        scheduleMapper.update(null, new LambdaUpdateWrapper<CrawlSchedule>()
                .eq(CrawlSchedule::getId, schedule.getId())
                .set(CrawlSchedule::getNextRunTime, nextRun)
                .set(CrawlSchedule::getLastStatus, status)
                .set(CrawlSchedule::getUpdatedAt, now));
        schedule.setNextRunTime(nextRun);
        schedule.setLastStatus(status);
    }

    @Override
    public void markRetry(CrawlSchedule schedule, String status) {
        LocalDateTime now = LocalDateTime.now();
        scheduleMapper.update(null, new LambdaUpdateWrapper<CrawlSchedule>()
                .eq(CrawlSchedule::getId, schedule.getId())
                .set(CrawlSchedule::getLastStatus, status)
                .set(CrawlSchedule::getUpdatedAt, now));
        schedule.setLastStatus(status);
    }

    @Override
    public void disable(CrawlSchedule schedule, String status) {
        LocalDateTime now = LocalDateTime.now();
        scheduleMapper.update(null, new LambdaUpdateWrapper<CrawlSchedule>()
                .eq(CrawlSchedule::getId, schedule.getId())
                .set(CrawlSchedule::getEnabled, 0)
                .set(CrawlSchedule::getNextRunTime, null)
                .set(CrawlSchedule::getLastStatus, status)
                .set(CrawlSchedule::getUpdatedAt, now));
        schedule.setEnabled(0);
        schedule.setNextRunTime(null);
        schedule.setLastStatus(status);
    }

    @Override
    public void refreshLastStatuses() {
        List<CrawlSchedule> pending = scheduleMapper.selectList(new LambdaQueryWrapper<CrawlSchedule>()
                .isNotNull(CrawlSchedule::getLastTaskId)
                .in(CrawlSchedule::getLastStatus, CrawlStatus.TASK_PENDING, CrawlStatus.TASK_RUNNING));
        for (CrawlSchedule schedule : pending) {
            CrawlTask task = taskMapper.selectById(schedule.getLastTaskId());
            if (task == null || task.getStatus() == null) {
                continue;
            }
            if (!task.getStatus().equals(schedule.getLastStatus())) {
                schedule.setLastStatus(task.getStatus());
                schedule.setUpdatedAt(LocalDateTime.now());
                scheduleMapper.update(null, new LambdaUpdateWrapper<CrawlSchedule>()
                        .eq(CrawlSchedule::getId, schedule.getId())
                        .set(CrawlSchedule::getLastStatus, task.getStatus())
                        .set(CrawlSchedule::getUpdatedAt, LocalDateTime.now()));
            }
        }
    }

    @Override
    public LocalDateTime nextRun(String cron, LocalDateTime from) {
        try {
            return CronExpression.parse(cron).next(from);
        } catch (IllegalArgumentException e) {
            throw new BizException(ResultCode.PARAM_ERROR, "cron 格式不正确，示例：0 0 3 * * ?");
        }
    }

    private void validateCron(String cron) {
        try {
            CronExpression.parse(cron);
        } catch (IllegalArgumentException e) {
            throw new BizException(ResultCode.PARAM_ERROR, "cron 格式不正确，示例：0 0 3 * * ?");
        }
    }

    private CrawlSchedule findBySource(Long sourceId) {
        return scheduleMapper.selectOne(new LambdaQueryWrapper<CrawlSchedule>()
                .eq(CrawlSchedule::getSourceId, sourceId)
                .last("LIMIT 1"));
    }

    private NewsSource requireSource(Long sourceId) {
        NewsSource source = sourceMapper.selectById(sourceId);
        if (source == null) {
            throw new BizException(ResultCode.NOT_FOUND, "新闻源不存在");
        }
        return source;
    }

    private int defaultPages(NewsSource source) {
        return source.getMaxPages() == null
                ? properties.getCrawl().getDefaultMaxPages() : source.getMaxPages();
    }

    private ScheduleVO toVO(NewsSource source, CrawlSchedule schedule) {
        ScheduleVO vo = new ScheduleVO();
        vo.setSourceId(source.getId());
        vo.setSourceName(source.getName());
        vo.setSourceCode(source.getCode());
        vo.setCategoryId(source.getCategoryId());
        vo.setSourceEnabled(source.getEnabled() != null && source.getEnabled() == 1);
        if (schedule == null) {
            vo.setCron(DEFAULT_CRON);
            vo.setMode(CrawlStatus.MODE_INCREMENTAL);
            vo.setMaxPages(defaultPages(source));
            vo.setEnabled(0);
        } else {
            vo.setId(schedule.getId());
            vo.setCron(schedule.getCron());
            vo.setMode(schedule.getMode());
            vo.setMaxPages(schedule.getMaxPages());
            vo.setEnabled(schedule.getEnabled());
            vo.setLastRunTime(schedule.getLastRunTime());
            vo.setNextRunTime(schedule.getNextRunTime());
            vo.setLastTaskId(schedule.getLastTaskId());
            vo.setLastStatus(schedule.getLastStatus());
        }
        return vo;
    }
}
