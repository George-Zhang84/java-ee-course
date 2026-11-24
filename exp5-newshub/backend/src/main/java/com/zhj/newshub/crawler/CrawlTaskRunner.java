package com.zhj.newshub.crawler;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.zhj.newshub.common.BizException;
import com.zhj.newshub.common.ResultCode;
import com.zhj.newshub.config.NewsHubProperties;
import com.zhj.newshub.crawler.fetch.FetchException;
import com.zhj.newshub.crawler.fetch.FetchResult;
import com.zhj.newshub.crawler.fetch.HostRateLimiter;
import com.zhj.newshub.crawler.fetch.HttpPageFetcher;
import com.zhj.newshub.crawler.fetch.UrlNormalizer;
import com.zhj.newshub.crawler.image.ImageLocalizer;
import com.zhj.newshub.crawler.image.LocalizedResult;
import com.zhj.newshub.crawler.parse.ArticleResult;
import com.zhj.newshub.crawler.parse.CrawlParseException;
import com.zhj.newshub.crawler.parse.ListItem;
import com.zhj.newshub.crawler.parse.ListPageResult;
import com.zhj.newshub.crawler.parse.SourceParser;
import com.zhj.newshub.crawler.store.NewsStoreService;
import com.zhj.newshub.crawler.store.StoreResult;
import com.zhj.newshub.entity.CrawlItem;
import com.zhj.newshub.entity.CrawlTask;
import com.zhj.newshub.entity.News;
import com.zhj.newshub.entity.NewsSource;
import com.zhj.newshub.mapper.CrawlItemMapper;
import com.zhj.newshub.mapper.CrawlTaskMapper;
import com.zhj.newshub.mapper.NewsMapper;
import com.zhj.newshub.mapper.NewsSourceMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * 抓取任务执行器：生产者-消费者流水线。
 *
 * <pre>
 *  [任务线程] 发现列表页 → 解析详情 URL → 写入 crawl_item(PENDING)
 *                                   ↓ 提交
 *  [fetch 池] 限速 → HTTP 抓取（失败重试/退避）→ 提交解析
 *                                   ↓ 提交
 *  [parse 池] Jsoup 解析 → 图片本地化（image 池）→ 幂等入库 → 更新条目状态
 * </pre>
 *
 * <p>任务线程不等待每一页抓完，而是持续发现下一页；通过 pending 计数
 * 等待所有在途任务结束。池满时 CallerRunsPolicy 让提交者自己执行，
 * 形成反压，避免队列无限堆积。
 */
@Slf4j
@Component
public class CrawlTaskRunner {

    private final NewsHubProperties properties;
    private final CrawlTaskManager taskManager;
    private final CrawlMetrics metrics;
    private final CrawlLogService logService;
    private final HtmlSnapshotService snapshotService;
    private final HttpPageFetcher fetcher;
    private final HostRateLimiter rateLimiter;
    private final SourceParser parser;
    private final ImageLocalizer imageLocalizer;
    private final NewsStoreService storeService;
    private final NewsMapper newsMapper;
    private final CrawlTaskMapper taskMapper;
    private final CrawlItemMapper itemMapper;
    private final NewsSourceMapper sourceMapper;
    private final ThreadPoolTaskExecutor listExecutor;
    private final ThreadPoolTaskExecutor fetchExecutor;
    private final ThreadPoolTaskExecutor parseExecutor;

    public CrawlTaskRunner(NewsHubProperties properties,
                           CrawlTaskManager taskManager,
                           CrawlMetrics metrics,
                           CrawlLogService logService,
                           HtmlSnapshotService snapshotService,
                           HttpPageFetcher fetcher,
                           HostRateLimiter rateLimiter,
                           SourceParser parser,
                           ImageLocalizer imageLocalizer,
                           NewsStoreService storeService,
                           NewsMapper newsMapper,
                           CrawlTaskMapper taskMapper,
                           CrawlItemMapper itemMapper,
                           NewsSourceMapper sourceMapper,
                           @Qualifier("crawlListExecutor") ThreadPoolTaskExecutor listExecutor,
                           @Qualifier("crawlFetchExecutor") ThreadPoolTaskExecutor fetchExecutor,
                           @Qualifier("crawlParseExecutor") ThreadPoolTaskExecutor parseExecutor) {
        this.properties = properties;
        this.taskManager = taskManager;
        this.metrics = metrics;
        this.logService = logService;
        this.snapshotService = snapshotService;
        this.fetcher = fetcher;
        this.rateLimiter = rateLimiter;
        this.parser = parser;
        this.imageLocalizer = imageLocalizer;
        this.storeService = storeService;
        this.newsMapper = newsMapper;
        this.taskMapper = taskMapper;
        this.itemMapper = itemMapper;
        this.sourceMapper = sourceMapper;
        this.listExecutor = listExecutor;
        this.fetchExecutor = fetchExecutor;
        this.parseExecutor = parseExecutor;
    }

    /**
     * 全量/增量任务入口。
     */
    public void run(Long taskId) {
        CrawlTask task = taskMapper.selectById(taskId);
        if (task == null) {
            log.warn("任务不存在 taskId={}", taskId);
            return;
        }
        if (CrawlStatus.TASK_CANCELED.equals(task.getStatus())) {
            log.info("任务已被取消，跳过执行 taskId={}", taskId);
            return;
        }
        NewsSource source = sourceMapper.selectById(task.getSourceId());
        if (source == null) {
            finishWithError(task, "新闻源不存在或已删除");
            return;
        }
        CrawlTaskContext context = new CrawlTaskContext(task, source);
        if (!taskManager.register(context)) {
            finishWithError(task, "该新闻源已有任务在运行");
            return;
        }
        try {
            if (!startTask(task)) {
                logService.warn(taskId, null, CrawlStatus.STAGE_TASK,
                        "任务在排队期间已被取消，跳过执行", source.getListUrl(), null, null);
                return;
            }
            logService.info(taskId, null, CrawlStatus.STAGE_TASK,
                    "任务启动 source=" + source.getName() + " mode=" + task.getMode()
                            + " maxPages=" + task.getMaxPages(), source.getListUrl(), null, null);
            discoverAndCrawl(context);
            boolean idle = context.awaitIdle(timeoutMs());
            finalizeTask(context, idle);
        } catch (Exception e) {
            log.error("任务执行失败 taskId={}", taskId, e);
            logService.error(taskId, null, CrawlStatus.STAGE_TASK, "任务异常: " + e.getMessage(),
                    source.getListUrl(), null, null);
            if (task.getStartTime() != null) {
                context.markDiscoveryDone();
                context.awaitIdle(60_000);
                finalizeWithError(context, e.getMessage());
            } else {
                finishWithError(task, truncate(e.getMessage(), 900));
            }
        } finally {
            taskManager.unregister(context);
        }
    }

    /**
     * 断点续爬/失败重试：不再重新发现列表，只处理上一任务未完成的条目。
     */
    public void runResume(Long taskId, Long sourceTaskId) {
        CrawlTask task = taskMapper.selectById(taskId);
        if (task == null) {
            return;
        }
        NewsSource source = sourceMapper.selectById(task.getSourceId());
        if (source == null) {
            finishWithError(task, "新闻源不存在或已删除");
            return;
        }
        List<CrawlItem> unfinished = itemMapper.selectByStatuses(sourceTaskId,
                List.of(CrawlStatus.ITEM_PENDING, CrawlStatus.ITEM_FETCHING,
                        CrawlStatus.ITEM_PARSING, CrawlStatus.ITEM_FAILED));
        if (unfinished.isEmpty()) {
            finishWithError(task, "没有需要续爬的条目");
            return;
        }
        CrawlTaskContext context = new CrawlTaskContext(task, source);
        if (!taskManager.register(context)) {
            finishWithError(task, "该新闻源已有任务在运行");
            return;
        }
        try {
            if (!startTask(task)) {
                logService.warn(taskId, null, CrawlStatus.STAGE_TASK,
                        "任务在排队期间已被取消，跳过续爬", source.getListUrl(), null, null);
                return;
            }
            task.setTotalUrls(unfinished.size());
            taskMapper.updateById(task);
            logService.info(taskId, null, CrawlStatus.STAGE_TASK,
                    "断点续爬启动 来源任务=" + sourceTaskId + " 待处理=" + unfinished.size(),
                    source.getListUrl(), null, null);

            for (CrawlItem old : unfinished) {
                if (context.isCanceled()) {
                    break;
                }
                if (!context.markSeen(old.getUrlMd5())) {
                    continue;
                }
                CrawlItem item = new CrawlItem();
                item.setTaskId(taskId);
                item.setSourceId(source.getId());
                item.setPageNo(old.getPageNo());
                item.setUrl(old.getUrl());
                item.setUrlMd5(old.getUrlMd5());
                item.setTitleGuess(old.getTitleGuess());
                item.setStatus(CrawlStatus.ITEM_PENDING);
                item.setRetryCount(old.getRetryCount() == null ? 0 : old.getRetryCount());
                item.setCreatedAt(LocalDateTime.now());
                itemMapper.insert(item);
                context.incrementDiscovered();

                ListItem listItem = new ListItem();
                listItem.setUrl(old.getUrl());
                listItem.setTitle(old.getTitleGuess());
                submitDetail(context, source, item, listItem);
            }
            context.markDiscoveryDone();
            boolean idle = context.awaitIdle(timeoutMs());
            finalizeTask(context, idle);
        } catch (Exception e) {
            log.error("断点续爬失败 taskId={}", taskId, e);
            if (task.getStartTime() != null) {
                context.markDiscoveryDone();
                context.awaitIdle(60_000);
                finalizeWithError(context, e.getMessage());
            } else {
                finishWithError(task, truncate(e.getMessage(), 900));
            }
        } finally {
            taskManager.unregister(context);
        }
    }

    private void discoverAndCrawl(CrawlTaskContext context) {
        CrawlTask task = context.getTask();
        NewsSource source = context.getSource();
        int maxPages = resolveMaxPages(task);
        task.setMaxPages(maxPages);

        String pageUrl = source.getListUrl();
        int pageNo = 1;
        int consecutiveExisting = 0;
        int threshold = properties.getCrawl().getIncrementalExistingThreshold();
        boolean incremental = CrawlStatus.MODE_INCREMENTAL.equals(task.getMode());
        Set<String> visitedPages = new HashSet<>();

        while (pageUrl != null && pageNo <= maxPages) {
            if (context.isCanceled()) {
                logService.warn(task.getId(), null, CrawlStatus.STAGE_TASK,
                        "任务被取消，停止翻页", pageUrl, null, null);
                break;
            }
            if (!visitedPages.add(UrlNormalizer.normalize(pageUrl))) {
                logService.warn(task.getId(), null, CrawlStatus.STAGE_LIST,
                        "检测到分页循环，停止翻页", pageUrl, null, null);
                break;
            }
            context.setPageNo(pageNo);
            task.setTotalPages(pageNo);
            task.setCheckpointPage(pageNo);
            taskMapper.updateById(task);

            ListPageResult listPage = fetchListPage(context, pageUrl, pageNo);
            if (listPage.getItems().isEmpty()) {
                if (pageNo == 1) {
                    throw new BizException(ResultCode.PARSE_ERROR,
                            "列表页没有解析到任何新闻，请检查列表选择器: " + source.getListItemSelector());
                }
                logService.warn(task.getId(), null, CrawlStatus.STAGE_LIST,
                        "该页没有新闻，停止翻页", pageUrl, null, null);
                break;
            }
            logService.info(task.getId(), null, CrawlStatus.STAGE_LIST,
                    "列表页解析完成 items=" + listPage.getItems().size()
                            + (listPage.getTotalText() == null ? "" : " " + listPage.getTotalText()),
                    pageUrl, null, null);

            Set<String> existing = incremental ? loadExistingMd5(listPage.getItems()) : Set.of();
            boolean stopAfterPage = false;
            for (ListItem listItem : listPage.getItems()) {
                if (context.isCanceled()) {
                    break;
                }
                String md5 = UrlNormalizer.md5(listItem.getUrl());
                if (!context.markSeen(md5)) {
                    continue;
                }
                CrawlItem item = createItem(context, listItem, pageNo);
                if (incremental && existing.contains(md5)) {
                    skipExisting(context, item);
                    consecutiveExisting++;
                    if (consecutiveExisting >= threshold) {
                        logService.info(task.getId(), null, CrawlStatus.STAGE_LIST,
                                "增量模式连续命中 " + consecutiveExisting + " 条已存在新闻，停止翻页",
                                pageUrl, null, null);
                        stopAfterPage = true;
                        break;
                    }
                    continue;
                }
                consecutiveExisting = 0;
                submitDetail(context, source, item, listItem);
            }
            if (stopAfterPage) {
                break;
            }
            pageUrl = listPage.getNextPageUrl();
            pageNo++;
        }
        context.markDiscoveryDone();
    }

    private ListPageResult fetchListPage(CrawlTaskContext context, String pageUrl, int pageNo) {
        CrawlTask task = context.getTask();
        NewsSource source = context.getSource();
        Future<ListPageResult> future = listExecutor.submit(() -> {
            long start = System.currentTimeMillis();
            rateLimiter.acquirePage(pageUrl, qps(source));
            FetchResult result = fetcher.fetchPageWithRetry(pageUrl, source.getCharset());
            ListPageResult parsed = parser.parseList(source, result.body(), result.finalUrl(), pageNo);
            log.debug("列表抓取 taskId={} page={} status={} elapsed={}ms",
                    task.getId(), pageNo, result.statusCode(), result.elapsedMs());
            return parsed;
        });
        long timeout = (long) (properties.getCrawl().getMaxRetries() + 1)
                * properties.getCrawl().getReadTimeoutMs() + 20_000;
        try {
            return future.get(timeout, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            future.cancel(true);
            throw new BizException(ResultCode.FETCH_ERROR, "列表页抓取超时: " + pageUrl);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof BizException biz) {
                throw biz;
            }
            throw new BizException(ResultCode.FETCH_ERROR,
                    "列表页抓取失败: " + pageUrl + " " + (cause == null ? e.getMessage() : cause.getMessage()));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BizException(ResultCode.FETCH_ERROR, "列表页抓取被中断");
        }
    }

    private void submitDetail(CrawlTaskContext context, NewsSource source, CrawlItem item, ListItem listItem) {
        context.registerTask();
        Runnable task = () -> fetchAndDispatch(context, source, item);
        try {
            fetchExecutor.execute(task);
        } catch (RejectedExecutionException e) {
            // 线程池饱和且拒绝策略未兜住时，降级到调用线程执行，保证条目不丢
            log.warn("fetch 线程池拒绝任务，改为调用线程执行 itemId={}", item.getId());
            task.run();
        }
    }

    private void fetchAndDispatch(CrawlTaskContext context, NewsSource source, CrawlItem item) {
        boolean handedOff = false;
        try {
            if (context.isCanceled()) {
                deferItem(context, item, "任务已取消，等待续爬");
                return;
            }
            markItem(item, CrawlStatus.ITEM_FETCHING, null, null, null);
            long start = System.currentTimeMillis();
            rateLimiter.acquirePage(item.getUrl(), qps(source));
            FetchResult result = fetcher.fetchPageWithRetry(item.getUrl(), source.getCharset());
            long elapsed = System.currentTimeMillis() - start;
            context.getFetched().increment();
            metrics.incFetched();

            markItem(item, CrawlStatus.ITEM_PARSING, result.statusCode(), null, elapsed);
            if (context.isCanceled()) {
                deferItem(context, item, "任务已取消，等待续爬");
                return;
            }

            Runnable parseTask = () -> {
                try {
                    parseAndStore(context, source, item, result);
                } finally {
                    context.completeTask();
                }
            };
            try {
                parseExecutor.execute(parseTask);
                handedOff = true;
            } catch (RejectedExecutionException e) {
                log.warn("parse 线程池拒绝任务，改为调用线程执行 itemId={}", item.getId());
                parseTask.run();
                handedOff = true;
            }
        } catch (FetchException e) {
            context.getFailed().increment();
            metrics.incFailed();
            failItem(context, item, e.getHttpStatus(), "抓取失败: " + e.getMessage());
        } catch (Exception e) {
            context.getFailed().increment();
            metrics.incFailed();
            failItem(context, item, null, "抓取异常: " + e.getMessage());
        } finally {
            if (!handedOff) {
                context.completeTask();
            }
        }
    }

    private void parseAndStore(CrawlTaskContext context, NewsSource source, CrawlItem item, FetchResult result) {
        long start = System.currentTimeMillis();
        try {
            if (context.isCanceled()) {
                deferItem(context, item, "任务已取消，等待续爬");
                return;
            }
            ArticleResult article = parser.parseArticle(source, result.body(), result.finalUrl());
            LocalizedResult localized = imageLocalizer.localize(article.getContentHtml(), article.getImages());
            if (localized.getLocalizedCount() > 0) {
                context.getImages().add(localized.getLocalizedCount());
                metrics.incImages(localized.getLocalizedCount());
            }
            if (context.isCanceled()) {
                deferItem(context, item, "任务已取消，等待续爬");
                return;
            }

            News news = buildNews(context, source, item, article, result);
            StoreResult storeResult = storeService.store(news, localized);
            context.getParsed().increment();
            metrics.incParsed();
            if (storeResult.inserted()) {
                context.getInserted().increment();
            } else if (storeResult.updated()) {
                context.getUpdated().increment();
            } else {
                context.getSkipped().increment();
            }

            long elapsed = System.currentTimeMillis() - start;
            markItem(item, CrawlStatus.ITEM_SUCCESS, result.statusCode(), null, elapsed);
            logService.info(item.getTaskId(), item.getId(), CrawlStatus.STAGE_STORE,
                    "入库成功 newsId=" + storeResult.newsId() + " rows=" + storeResult.affectedRows()
                            + " images=" + localized.getLocalizedCount() + " title=" + truncate(article.getTitle(), 60),
                    item.getUrl(), result.statusCode(), elapsed);
        } catch (CrawlParseException e) {
            String snapshot = snapshotService.save(item.getTaskId(), item.getUrlMd5(), result.body());
            context.getFailed().increment();
            metrics.incFailed();
            failItem(context, item, result.statusCode(),
                    "解析失败: " + e.getMessage() + (snapshot == null ? "" : " | 快照: " + snapshot));
        } catch (Exception e) {
            log.error("解析/入库异常 taskId={} itemId={}", item.getTaskId(), item.getId(), e);
            context.getFailed().increment();
            metrics.incFailed();
            failItem(context, item, result.statusCode(), "入库异常: " + e.getMessage());
        }
    }

    private News buildNews(CrawlTaskContext context, NewsSource source, CrawlItem item,
                           ArticleResult article, FetchResult result) {
        News news = new News();
        news.setSourceId(source.getId());
        news.setCategoryId(source.getCategoryId());
        news.setTitle(truncate(article.getTitle(), 300));
        news.setUrl(truncate(result.finalUrl(), 1000));
        news.setUrlMd5(item.getUrlMd5());
        news.setSummary(truncate(article.getSummary(), 500));
        news.setContentText(article.getContentText());
        news.setCoverImage(article.getCoverUrl());
        news.setAuthor(truncate(article.getAuthor(), 100));
        news.setOrigin(truncate(article.getOrigin(), 100));
        news.setPublishTime(article.getPublishTime() == null ? LocalDateTime.now() : article.getPublishTime());
        news.setWordCount(article.getWordCount());
        news.setContentHash(article.getContentHash());
        return news;
    }

    private CrawlItem createItem(CrawlTaskContext context, ListItem listItem, int pageNo) {
        CrawlItem item = new CrawlItem();
        item.setTaskId(context.getTask().getId());
        item.setSourceId(context.getSource().getId());
        item.setPageNo(pageNo);
        item.setUrl(truncate(listItem.getUrl(), 1000));
        item.setUrlMd5(UrlNormalizer.md5(listItem.getUrl()));
        item.setTitleGuess(truncate(listItem.getTitle(), 300));
        item.setStatus(CrawlStatus.ITEM_PENDING);
        item.setRetryCount(0);
        item.setCreatedAt(LocalDateTime.now());
        itemMapper.insert(item);
        context.incrementDiscovered();
        return item;
    }

    private void skipExisting(CrawlTaskContext context, CrawlItem item) {
        item.setStatus(CrawlStatus.ITEM_SKIPPED);
        item.setFinishedAt(LocalDateTime.now());
        item.setDurationMs(0L);
        itemMapper.updateById(item);
        context.getSkipped().increment();
    }

    /**
     * 取消时不要把条目记为 SKIPPED：SKIPPED 表示“增量模式已存在”，
     * 续爬时不会被再次处理。这里回退为 PENDING，让断点续爬能捡起来。
     */
    private void deferItem(CrawlTaskContext context, CrawlItem item, String reason) {
        itemMapper.update(null, Wrappers.<CrawlItem>lambdaUpdate()
                .eq(CrawlItem::getId, item.getId())
                .set(CrawlItem::getStatus, CrawlStatus.ITEM_PENDING)
                .set(CrawlItem::getErrorMsg, reason)
                .set(CrawlItem::getFinishedAt, null)
                .set(CrawlItem::getDurationMs, null));
        item.setStatus(CrawlStatus.ITEM_PENDING);
        logService.warn(item.getTaskId(), item.getId(), CrawlStatus.STAGE_TASK, reason,
                item.getUrl(), null, null);
    }

    private void failItem(CrawlTaskContext context, CrawlItem item, Integer httpStatus, String message) {
        item.setStatus(CrawlStatus.ITEM_FAILED);
        item.setHttpStatus(httpStatus);
        item.setErrorMsg(truncate(message, 900));
        item.setFinishedAt(LocalDateTime.now());
        itemMapper.updateById(item);
        logService.error(item.getTaskId(), item.getId(), CrawlStatus.STAGE_FETCH, message,
                item.getUrl(), httpStatus, null);
        log.warn("条目失败 taskId={} itemId={} url={} reason={}",
                item.getTaskId(), item.getId(), item.getUrl(), message);
    }

    private void markItem(CrawlItem item, String status, Integer httpStatus, String error, Long durationMs) {
        var update = Wrappers.<CrawlItem>lambdaUpdate()
                .eq(CrawlItem::getId, item.getId())
                .set(CrawlItem::getStatus, status);
        if (httpStatus != null) {
            update.set(CrawlItem::getHttpStatus, httpStatus);
        }
        if (error != null) {
            update.set(CrawlItem::getErrorMsg, truncate(error, 900));
        }
        if (durationMs != null) {
            update.set(CrawlItem::getDurationMs, durationMs);
        }
        if (CrawlStatus.ITEM_SUCCESS.equals(status) || CrawlStatus.ITEM_FAILED.equals(status)
                || CrawlStatus.ITEM_SKIPPED.equals(status)) {
            update.set(CrawlItem::getFinishedAt, LocalDateTime.now());
        }
        itemMapper.update(null, update);
        item.setStatus(status);
    }

    private Set<String> loadExistingMd5(List<ListItem> items) {
        List<String> md5s = new ArrayList<>(items.size());
        for (ListItem item : items) {
            md5s.add(UrlNormalizer.md5(item.getUrl()));
        }
        Set<String> existing = new HashSet<>();
        for (int i = 0; i < md5s.size(); i += 500) {
            List<String> chunk = md5s.subList(i, Math.min(i + 500, md5s.size()));
            existing.addAll(newsMapper.selectExistingUrlMd5(chunk));
        }
        return existing;
    }

    private boolean startTask(CrawlTask task) {
        CrawlTask fresh = taskMapper.selectById(task.getId());
        if (fresh == null || CrawlStatus.TASK_CANCELED.equals(fresh.getStatus())) {
            return false;
        }
        LocalDateTime now = LocalDateTime.now();
        task.setStatus(CrawlStatus.TASK_RUNNING);
        task.setStartTime(now);
        task.setEndTime(null);
        task.setDurationMs(null);
        task.setErrorMsg(null);
        task.setTotalUrls(0);
        taskMapper.updateById(task);
        return true;
    }

    private void finalizeTask(CrawlTaskContext context, boolean idle) {
        CrawlTask task = context.getTask();
        context.applyCounters(task);
        if (context.isCanceled()) {
            task.setStatus(CrawlStatus.TASK_CANCELED);
            task.setErrorMsg("任务已取消，可在任务列表中断点续爬");
        } else if (!idle) {
            task.setStatus(CrawlStatus.TASK_STOPPED);
            task.setErrorMsg("任务超时，已停止；未完成条目可断点续爬");
        } else if (task.getFailedCount() != null && task.getFailedCount() > 0) {
            task.setStatus(task.getInsertedCount() + task.getUpdatedCount() > 0
                    ? CrawlStatus.TASK_PARTIAL : CrawlStatus.TASK_FAILED);
            task.setErrorMsg("部分条目失败，可对失败条目重试");
        } else {
            task.setStatus(CrawlStatus.TASK_SUCCESS);
        }
        task.setEndTime(LocalDateTime.now());
        if (task.getStartTime() != null) {
            task.setDurationMs(java.time.Duration.between(task.getStartTime(), task.getEndTime()).toMillis());
        }
        taskMapper.updateById(task);

        logService.info(task.getId(), null, CrawlStatus.STAGE_TASK,
                "任务结束 status=" + task.getStatus()
                        + " total=" + task.getTotalUrls()
                        + " inserted=" + task.getInsertedCount()
                        + " updated=" + task.getUpdatedCount()
                        + " skipped=" + task.getSkippedCount()
                        + " failed=" + task.getFailedCount()
                        + " images=" + task.getImageCount(),
                context.getSource().getListUrl(), null, task.getDurationMs());
    }

    private void finalizeWithError(CrawlTaskContext context, String message) {
        CrawlTask task = context.getTask();
        context.applyCounters(task);
        if (context.isCanceled()) {
            task.setStatus(CrawlStatus.TASK_CANCELED);
        } else if ((task.getParsedCount() != null && task.getParsedCount() > 0)
                || (task.getInsertedCount() != null && task.getInsertedCount() > 0)
                || (task.getUpdatedCount() != null && task.getUpdatedCount() > 0)) {
            task.setStatus(CrawlStatus.TASK_PARTIAL);
        } else {
            task.setStatus(CrawlStatus.TASK_FAILED);
        }
        task.setErrorMsg(truncate(message, 900));
        task.setEndTime(LocalDateTime.now());
        if (task.getStartTime() != null) {
            task.setDurationMs(java.time.Duration.between(task.getStartTime(), task.getEndTime()).toMillis());
        }
        taskMapper.updateById(task);
        logService.error(task.getId(), null, CrawlStatus.STAGE_TASK,
                "任务异常结束 status=" + task.getStatus() + " msg=" + message,
                context.getSource().getListUrl(), null, task.getDurationMs());
    }

    private void finishWithError(CrawlTask task, String message) {
        task.setStatus(CrawlStatus.TASK_FAILED);
        task.setEndTime(LocalDateTime.now());
        if (task.getStartTime() != null) {
            task.setDurationMs(java.time.Duration.between(task.getStartTime(), task.getEndTime()).toMillis());
        }
        task.setErrorMsg(truncate(message, 900));
        taskMapper.updateById(task);
        logService.error(task.getId(), null, CrawlStatus.STAGE_TASK, message,
                task.getSourceName(), null, null);
    }

    private int resolveMaxPages(CrawlTask task) {
        int max = task.getMaxPages() == null ? properties.getCrawl().getDefaultMaxPages() : task.getMaxPages();
        return Math.max(1, Math.min(max, properties.getCrawl().getHardMaxPages()));
    }

    private double qps(NewsSource source) {
        double global = properties.getCrawl().getPageQps();
        if (source.getQps() == null) {
            return global;
        }
        return Math.min(global, source.getQps().doubleValue());
    }

    private long timeoutMs() {
        return Math.max(1, properties.getCrawl().getTaskTimeoutMinutes()) * 60_000;
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
