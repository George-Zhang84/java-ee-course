package com.zhj.newshub.crawler;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 运行中任务注册表：既用于“同源只允许一个任务”的互斥，
 * 也用于监控页读取实时状态。
 */
@Slf4j
@Component
public class CrawlTaskManager {

    private final Map<Long, CrawlTaskContext> byTaskId = new ConcurrentHashMap<>();
    private final Map<Long, Long> bySourceId = new ConcurrentHashMap<>();

    public boolean register(CrawlTaskContext context) {
        Long sourceId = context.getSource().getId();
        Long previous = bySourceId.putIfAbsent(sourceId, context.getTask().getId());
        if (previous != null) {
            log.warn("新闻源 {} 已有运行中任务 {}，拒绝任务 {}",
                    sourceId, previous, context.getTask().getId());
            return false;
        }
        byTaskId.put(context.getTask().getId(), context);
        return true;
    }

    public void unregister(CrawlTaskContext context) {
        byTaskId.remove(context.getTask().getId());
        bySourceId.remove(context.getSource().getId(), context.getTask().getId());
    }

    public Optional<CrawlTaskContext> find(Long taskId) {
        return Optional.ofNullable(byTaskId.get(taskId));
    }

    public boolean cancel(Long taskId, String reason) {
        CrawlTaskContext context = byTaskId.get(taskId);
        if (context == null) {
            return false;
        }
        context.cancel(reason);
        return true;
    }

    public boolean isSourceRunning(Long sourceId) {
        return bySourceId.containsKey(sourceId);
    }

    public Collection<CrawlTaskContext> runningContexts() {
        return List.copyOf(byTaskId.values());
    }

    public int runningCount() {
        return byTaskId.size();
    }
}
