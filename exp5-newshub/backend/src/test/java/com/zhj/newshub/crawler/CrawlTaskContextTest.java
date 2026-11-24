package com.zhj.newshub.crawler;

import com.zhj.newshub.entity.CrawlTask;
import com.zhj.newshub.entity.NewsSource;
import org.junit.jupiter.api.Test;

import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class CrawlTaskContextTest {

    @Test
    void waitsUntilAllRegisteredTasksCompleteAfterDiscovery() throws Exception {
        CrawlTaskContext context = new CrawlTaskContext(task(), source());
        context.registerTask();
        context.incrementDiscovered();
        context.registerTask();
        context.incrementDiscovered();

        Thread worker = new Thread(() -> {
            sleep(120);
            context.completeTask();
            sleep(120);
            context.completeTask();
        });
        worker.start();
        context.markDiscoveryDone();

        assertThat(context.awaitIdle(3000)).isTrue();
        assertThat(context.pendingCount()).isZero();
        assertThat(context.getDiscovered().sum()).isEqualTo(2);
    }

    @Test
    void deduplicatesUrlsAndSupportsCancel() {
        CrawlTaskContext context = new CrawlTaskContext(task(), source());
        assertThat(context.markSeen("abc")).isTrue();
        assertThat(context.markSeen("abc")).isFalse();

        context.cancel("测试取消");
        assertThat(context.isCanceled()).isTrue();
        assertThat(context.getCancelReason()).isEqualTo("测试取消");
    }

    private CrawlTask task() {
        CrawlTask task = new CrawlTask();
        task.setId(1L);
        return task;
    }

    private NewsSource source() {
        NewsSource source = new NewsSource();
        source.setId(1L);
        return source;
    }

    private void sleep(long millis) {
        try {
            TimeUnit.MILLISECONDS.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
