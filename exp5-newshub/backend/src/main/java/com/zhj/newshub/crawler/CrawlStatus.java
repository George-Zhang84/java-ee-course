package com.zhj.newshub.crawler;

/**
 * 抓取状态常量。数据库用字符串存储，便于排查与扩展，不用魔法数字。
 */
public final class CrawlStatus {

    private CrawlStatus() {
    }

    // 任务状态
    public static final String TASK_PENDING = "PENDING";
    public static final String TASK_RUNNING = "RUNNING";
    public static final String TASK_SUCCESS = "SUCCESS";
    public static final String TASK_PARTIAL = "PARTIAL";
    public static final String TASK_FAILED = "FAILED";
    public static final String TASK_CANCELED = "CANCELED";
    public static final String TASK_STOPPED = "STOPPED";

    // 任务模式
    public static final String MODE_FULL = "FULL";
    public static final String MODE_INCREMENTAL = "INCREMENTAL";
    public static final String MODE_RETRY = "RETRY";

    // 触发方式
    public static final String TRIGGER_MANUAL = "MANUAL";
    public static final String TRIGGER_SCHEDULED = "SCHEDULED";
    public static final String TRIGGER_RESUME = "RESUME";

    // 条目状态
    public static final String ITEM_PENDING = "PENDING";
    public static final String ITEM_FETCHING = "FETCHING";
    public static final String ITEM_PARSING = "PARSING";
    public static final String ITEM_SUCCESS = "SUCCESS";
    public static final String ITEM_SKIPPED = "SKIPPED";
    public static final String ITEM_FAILED = "FAILED";

    // 日志阶段
    public static final String STAGE_TASK = "TASK";
    public static final String STAGE_LIST = "LIST";
    public static final String STAGE_FETCH = "FETCH";
    public static final String STAGE_PARSE = "PARSE";
    public static final String STAGE_IMAGE = "IMAGE";
    public static final String STAGE_STORE = "STORE";

    // 日志级别
    public static final String LEVEL_INFO = "INFO";
    public static final String LEVEL_WARN = "WARN";
    public static final String LEVEL_ERROR = "ERROR";
}
