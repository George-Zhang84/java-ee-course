package com.zhj.newshub.crawler;

import com.zhj.newshub.common.BizException;
import com.zhj.newshub.common.ResultCode;
import com.zhj.newshub.entity.CrawlSchedule;
import com.zhj.newshub.entity.CrawlTask;
import com.zhj.newshub.entity.NewsSource;
import com.zhj.newshub.mapper.NewsSourceMapper;
import com.zhj.newshub.service.CrawlScheduleService;
import com.zhj.newshub.service.CrawlTaskService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CrawlScheduleDispatcherTest {

    @Mock
    private CrawlScheduleService scheduleService;
    @Mock
    private CrawlTaskService taskService;
    @Mock
    private NewsSourceMapper sourceMapper;
    @InjectMocks
    private CrawlScheduleDispatcher dispatcher;

    @Test
    void recordsStartedOnlyAfterTaskIsCreated() {
        CrawlSchedule schedule = schedule();
        LocalDateTime next = LocalDateTime.now().plusDays(1);
        when(scheduleService.due(any())).thenReturn(List.of(schedule));
        when(scheduleService.nextRun(anyString(), any())).thenReturn(next);
        when(sourceMapper.selectById(1L)).thenReturn(source());
        CrawlTask task = new CrawlTask();
        task.setId(14L);
        when(taskService.startScheduled(eq(1L), anyInt(), anyString())).thenReturn(task);

        dispatcher.scan();

        verify(scheduleService).markStarted(schedule, next, 14L);
        verify(scheduleService, never()).markRetry(any(), anyString());
        verify(scheduleService, never()).disable(any(), anyString());
    }

    @Test
    void keepsDueTimeForRetryWhenTaskCannotStart() {
        CrawlSchedule schedule = schedule();
        when(scheduleService.due(any())).thenReturn(List.of(schedule));
        when(scheduleService.nextRun(anyString(), any())).thenReturn(LocalDateTime.now().plusDays(1));
        when(sourceMapper.selectById(1L)).thenReturn(source());
        when(taskService.startScheduled(anyLong(), anyInt(), anyString()))
                .thenThrow(new BizException(ResultCode.TASK_RUNNING));

        dispatcher.scan();

        verify(scheduleService).markRetry(schedule, "SKIPPED");
        verify(scheduleService, never()).markStarted(any(), any(), any());
    }

    @Test
    void advancesWithoutFakeLastRunWhenSourceDisabled() {
        CrawlSchedule schedule = schedule();
        LocalDateTime next = LocalDateTime.now().plusDays(1);
        when(scheduleService.due(any())).thenReturn(List.of(schedule));
        when(scheduleService.nextRun(anyString(), any())).thenReturn(next);

        NewsSource disabled = source();
        disabled.setEnabled(0);
        when(sourceMapper.selectById(1L)).thenReturn(disabled);

        dispatcher.scan();

        verify(scheduleService).markSkipped(schedule, next, "SOURCE_DISABLED");
        verify(scheduleService, never()).markStarted(any(), any(), any());
    }

    private CrawlSchedule schedule() {
        CrawlSchedule schedule = new CrawlSchedule();
        schedule.setId(1L);
        schedule.setSourceId(1L);
        schedule.setCron("0 0 3 * * ?");
        schedule.setMaxPages(2);
        schedule.setEnabled(1);
        return schedule;
    }

    private NewsSource source() {
        NewsSource source = new NewsSource();
        source.setId(1L);
        source.setName("重庆大学 · 焦点新闻");
        source.setEnabled(1);
        return source;
    }
}
