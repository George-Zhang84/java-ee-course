package com.zhj.newshub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhj.newshub.common.BizException;
import com.zhj.newshub.common.PageResult;
import com.zhj.newshub.common.ResultCode;
import com.zhj.newshub.config.NewsHubProperties;
import com.zhj.newshub.crawler.CrawlStatus;
import com.zhj.newshub.crawler.CrawlTaskManager;
import com.zhj.newshub.crawler.CrawlTaskRunner;
import com.zhj.newshub.dto.request.ItemQuery;
import com.zhj.newshub.dto.request.LogQuery;
import com.zhj.newshub.dto.request.TaskQuery;
import com.zhj.newshub.dto.request.TaskStartRequest;
import com.zhj.newshub.entity.CrawlItem;
import com.zhj.newshub.entity.CrawlLog;
import com.zhj.newshub.entity.CrawlTask;
import com.zhj.newshub.entity.NewsSource;
import com.zhj.newshub.mapper.CrawlItemMapper;
import com.zhj.newshub.mapper.CrawlLogMapper;
import com.zhj.newshub.mapper.CrawlTaskMapper;
import com.zhj.newshub.mapper.NewsSourceMapper;
import com.zhj.newshub.security.LoginUser;
import com.zhj.newshub.service.CrawlTaskService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 抓取任务的创建、查询、取消与断点续爬。
 *
 * <p>start/resume 用 synchronized 串行化，避免同一新闻源同时插入两个任务；
 * 运行期互斥由 CrawlTaskManager 的 putIfAbsent 再兜一层。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrawlTaskServiceImpl implements CrawlTaskService {

    private static final DateTimeFormatter TASK_NO_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final AtomicInteger TASK_SEQ = new AtomicInteger(0);

    private final CrawlTaskMapper taskMapper;
    private final CrawlItemMapper itemMapper;
    private final CrawlLogMapper logMapper;
    private final NewsSourceMapper sourceMapper;
    private final CrawlTaskRunner runner;
    private final CrawlTaskManager taskManager;
    private final NewsHubProperties properties;
    @Qualifier("crawlTaskExecutor")
    private final ThreadPoolTaskExecutor taskExecutor;

    @Override
    public synchronized CrawlTask start(TaskStartRequest request, LoginUser operator) {
        return doStart(request.getSourceId(), request.getMode(), request.getMaxPages(),
                CrawlStatus.TRIGGER_MANUAL, operator, null);
    }

    @Override
    public synchronized CrawlTask startScheduled(Long sourceId, int maxPages, String operatorName) {
        NewsSource source = requireSource(sourceId);
        LoginUser system = new LoginUser(0L, operatorName, "ADMIN");
        return doStart(source.getId(), CrawlStatus.MODE_INCREMENTAL, maxPages,
                CrawlStatus.TRIGGER_SCHEDULED, system, null);
    }

    private CrawlTask doStart(Long sourceId, String mode, Integer maxPages, String trigger,
                              LoginUser operator, Long retryOfTaskId) {
        NewsSource source = requireSource(sourceId);
        if (source.getEnabled() == null || source.getEnabled() != 1) {
            throw new BizException(ResultCode.STATE_CONFLICT, "新闻源已禁用，无法启动抓取");
        }
        if (taskManager.isSourceRunning(sourceId)) {
            throw new BizException(ResultCode.TASK_RUNNING);
        }

        int pages = maxPages != null ? maxPages
                : (source.getMaxPages() == null ? properties.getCrawl().getDefaultMaxPages() : source.getMaxPages());
        pages = Math.max(1, Math.min(pages, properties.getCrawl().getHardMaxPages()));

        CrawlTask task = new CrawlTask();
        task.setTaskNo(generateTaskNo());
        task.setSourceId(source.getId());
        task.setSourceName(source.getName());
        task.setCategoryId(source.getCategoryId());
        task.setMode(mode);
        task.setTriggerType(trigger);
        task.setStatus(CrawlStatus.TASK_PENDING);
        task.setMaxPages(pages);
        task.setTotalPages(0);
        task.setTotalUrls(0);
        task.setFetchedCount(0);
        task.setParsedCount(0);
        task.setInsertedCount(0);
        task.setUpdatedCount(0);
        task.setSkippedCount(0);
        task.setFailedCount(0);
        task.setImageCount(0);
        task.setCheckpointPage(0);
        task.setRetryOfTaskId(retryOfTaskId);
        task.setOperatorId(operator == null ? null : operator.getId());
        task.setOperatorName(operator == null ? "系统" : operator.getUsername());
        task.setCreatedAt(LocalDateTime.now());
        task.setUpdatedAt(LocalDateTime.now());
        taskMapper.insert(task);

        try {
            taskExecutor.execute(() -> runner.run(task.getId()));
        } catch (RejectedExecutionException e) {
            task.setStatus(CrawlStatus.TASK_FAILED);
            task.setErrorMsg("任务线程池已满，请稍后重试");
            taskMapper.updateById(task);
            throw new BizException(ResultCode.SYSTEM_ERROR, "任务线程池已满，请稍后重试");
        }
        log.info("创建抓取任务 taskId={} taskNo={} source={} mode={} maxPages={}",
                task.getId(), task.getTaskNo(), source.getName(), mode, pages);
        return task;
    }

    @Override
    public synchronized CrawlTask resume(Long taskId, LoginUser operator) {
        CrawlTask origin = get(taskId);
        if (CrawlStatus.TASK_RUNNING.equals(origin.getStatus())
                || CrawlStatus.TASK_PENDING.equals(origin.getStatus())) {
            throw new BizException(ResultCode.STATE_CONFLICT, "任务正在运行，无需续爬");
        }
        NewsSource source = requireSource(origin.getSourceId());
        List<CrawlItem> unfinished = itemMapper.selectByStatuses(taskId,
                List.of(CrawlStatus.ITEM_PENDING, CrawlStatus.ITEM_FETCHING,
                        CrawlStatus.ITEM_PARSING, CrawlStatus.ITEM_FAILED));
        if (unfinished.isEmpty()) {
            throw new BizException(ResultCode.BIZ_ERROR, "该任务没有未完成或失败的条目");
        }

        CrawlTask task = new CrawlTask();
        task.setTaskNo(generateTaskNo());
        task.setSourceId(source.getId());
        task.setSourceName(source.getName());
        task.setCategoryId(source.getCategoryId());
        task.setMode(CrawlStatus.MODE_RETRY);
        task.setTriggerType(CrawlStatus.TRIGGER_RESUME);
        task.setStatus(CrawlStatus.TASK_PENDING);
        task.setMaxPages(origin.getMaxPages());
        task.setTotalPages(0);
        task.setTotalUrls(unfinished.size());
        task.setFetchedCount(0);
        task.setParsedCount(0);
        task.setInsertedCount(0);
        task.setUpdatedCount(0);
        task.setSkippedCount(0);
        task.setFailedCount(0);
        task.setImageCount(0);
        task.setCheckpointPage(origin.getCheckpointPage());
        task.setRetryOfTaskId(origin.getId());
        task.setOperatorId(operator == null ? null : operator.getId());
        task.setOperatorName(operator == null ? "系统" : operator.getUsername());
        task.setCreatedAt(LocalDateTime.now());
        task.setUpdatedAt(LocalDateTime.now());
        taskMapper.insert(task);

        try {
            taskExecutor.execute(() -> runner.runResume(task.getId(), origin.getId()));
        } catch (RejectedExecutionException e) {
            task.setStatus(CrawlStatus.TASK_FAILED);
            task.setErrorMsg("任务线程池已满，请稍后重试");
            taskMapper.updateById(task);
            throw new BizException(ResultCode.SYSTEM_ERROR, "任务线程池已满，请稍后重试");
        }
        log.info("创建断点续爬任务 taskId={} originTaskId={} 条目数={}", task.getId(), origin.getId(), unfinished.size());
        return task;
    }

    @Override
    public void cancel(Long taskId, LoginUser operator) {
        CrawlTask task = get(taskId);
        if (CrawlStatus.TASK_PENDING.equals(task.getStatus()) || CrawlStatus.TASK_RUNNING.equals(task.getStatus())) {
            if (!taskManager.cancel(taskId, "用户取消")) {
                task.setStatus(CrawlStatus.TASK_CANCELED);
                task.setEndTime(LocalDateTime.now());
                task.setErrorMsg("任务已取消");
                taskMapper.updateById(task);
            }
            return;
        }
        throw new BizException(ResultCode.STATE_CONFLICT, "当前任务状态不支持取消");
    }

    @Override
    public CrawlTask get(Long taskId) {
        CrawlTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BizException(ResultCode.NOT_FOUND, "抓取任务不存在");
        }
        return task;
    }

    @Override
    public PageResult<CrawlTask> page(TaskQuery query) {
        LambdaQueryWrapper<CrawlTask> wrapper = new LambdaQueryWrapper<CrawlTask>()
                .eq(query.getSourceId() != null, CrawlTask::getSourceId, query.getSourceId())
                .eq(query.getStatus() != null && !query.getStatus().isBlank(), CrawlTask::getStatus, query.getStatus())
                .and(query.getKeyword() != null && !query.getKeyword().isBlank(),
                        w -> w.like(CrawlTask::getTaskNo, query.getKeyword())
                                .or().like(CrawlTask::getSourceName, query.getKeyword()))
                .orderByDesc(CrawlTask::getId);
        Page<CrawlTask> page = taskMapper.selectPage(new Page<>(query.getPage(), query.getSize()), wrapper);
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getRecords());
    }

    @Override
    public PageResult<CrawlItem> items(Long taskId, ItemQuery query) {
        get(taskId);
        LambdaQueryWrapper<CrawlItem> wrapper = new LambdaQueryWrapper<CrawlItem>()
                .eq(CrawlItem::getTaskId, taskId)
                .eq(query.getStatus() != null && !query.getStatus().isBlank(), CrawlItem::getStatus, query.getStatus())
                .orderByAsc(CrawlItem::getId);
        Page<CrawlItem> page = itemMapper.selectPage(new Page<>(query.getPage(), query.getSize()), wrapper);
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getRecords());
    }

    @Override
    public PageResult<CrawlLog> logs(Long taskId, LogQuery query) {
        get(taskId);
        LambdaQueryWrapper<CrawlLog> wrapper = new LambdaQueryWrapper<CrawlLog>()
                .eq(CrawlLog::getTaskId, taskId)
                .eq(query.getLevel() != null && !query.getLevel().isBlank(), CrawlLog::getLevel, query.getLevel())
                .eq(query.getStage() != null && !query.getStage().isBlank(), CrawlLog::getStage, query.getStage())
                .orderByDesc(CrawlLog::getId);
        Page<CrawlLog> page = logMapper.selectPage(new Page<>(query.getPage(), query.getSize()), wrapper);
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getRecords());
    }

    private NewsSource requireSource(Long sourceId) {
        NewsSource source = sourceMapper.selectById(sourceId);
        if (source == null) {
            throw new BizException(ResultCode.NOT_FOUND, "新闻源不存在");
        }
        return source;
    }

    private String generateTaskNo() {
        int seq = Math.floorMod(TASK_SEQ.incrementAndGet(), 10000);
        return "CT" + LocalDateTime.now().format(TASK_NO_FORMAT) + String.format("%04d", seq);
    }
}
