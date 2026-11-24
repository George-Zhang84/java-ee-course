package com.zhj.newshub.crawler;

import com.zhj.newshub.entity.CrawlTask;
import com.zhj.newshub.entity.NewsSource;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.LongAdder;

/**
 * 单个抓取任务的运行时上下文。
 *
 * <p>关键点：
 * <ul>
 *   <li>pending 记录“已提交但未完成”的详情任务数，含抓取 + 解析两段；</li>
 *   <li>discoveryDone 标记列表页已发现完，避免 pending 短暂归零导致提前结束；</li>
 *   <li>seen 做任务内 URL 去重，数据库唯一索引做最终兜底。</li>
 * </ul>
 */
@Slf4j
@Getter
public class CrawlTaskContext {

    private final CrawlTask task;
    private final NewsSource source;
    private final Set<String> seenUrlMd5 = ConcurrentHashMap.newKeySet();
    private final AtomicInteger pending = new AtomicInteger();
    private final AtomicInteger currentPage = new AtomicInteger();
    private final AtomicBoolean discoveryDone = new AtomicBoolean(false);
    private final AtomicBoolean canceled = new AtomicBoolean(false);
    private final LongAdder fetched = new LongAdder();
    private final LongAdder parsed = new LongAdder();
    private final LongAdder inserted = new LongAdder();
    private final LongAdder updated = new LongAdder();
    private final LongAdder skipped = new LongAdder();
    private final LongAdder failed = new LongAdder();
    private final LongAdder images = new LongAdder();
    private final LongAdder discovered = new LongAdder();
    private final Object idleMonitor = new Object();
    private volatile String cancelReason;

    public CrawlTaskContext(CrawlTask task, NewsSource source) {
        this.task = task;
        this.source = source;
    }

    public boolean markSeen(String urlMd5) {
        return seenUrlMd5.add(urlMd5);
    }

    public void registerTask() {
        pending.incrementAndGet();
    }

    /** 每发现一个待处理 URL 调用一次（无论后续是抓取还是增量跳过） */
    public void incrementDiscovered() {
        discovered.increment();
    }

    public void completeTask() {
        int left = pending.decrementAndGet();
        if (left <= 0 && discoveryDone.get()) {
            synchronized (idleMonitor) {
                idleMonitor.notifyAll();
            }
        }
    }

    public void markDiscoveryDone() {
        discoveryDone.set(true);
        synchronized (idleMonitor) {
            idleMonitor.notifyAll();
        }
    }

    /**
     * 等待所有详情任务处理完。
     *
     * @return true 全部完成；false 超时
     */
    public boolean awaitIdle(long timeoutMs) {
        long deadline = System.currentTimeMillis() + timeoutMs;
        synchronized (idleMonitor) {
            while (!(discoveryDone.get() && pending.get() == 0)) {
                long remain = deadline - System.currentTimeMillis();
                if (remain <= 0) {
                    return false;
                }
                try {
                    idleMonitor.wait(Math.min(remain, 500));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            }
            return true;
        }
    }

    public void cancel(String reason) {
        cancelReason = reason;
        canceled.set(true);
    }

    public boolean isCanceled() {
        return canceled.get();
    }

    public int pendingCount() {
        return pending.get();
    }

    public int pageNo() {
        return currentPage.get();
    }

    public void setPageNo(int page) {
        currentPage.set(page);
    }

    /** 把内存计数写回任务对象，供定时落库与最终结算使用 */
    public void applyCounters(CrawlTask target) {
        target.setFetchedCount((int) fetched.sum());
        target.setParsedCount((int) parsed.sum());
        target.setInsertedCount((int) inserted.sum());
        target.setUpdatedCount((int) updated.sum());
        target.setSkippedCount((int) skipped.sum());
        target.setFailedCount((int) failed.sum());
        target.setImageCount((int) images.sum());
        target.setTotalUrls((int) discovered.sum());
        target.setCheckpointPage(currentPage.get());
    }
}
