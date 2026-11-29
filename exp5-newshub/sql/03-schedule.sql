-- =====================================================================
-- 03-schedule.sql —— 已有数据库的增量迁移：定时抓取策略
-- 适用：已经执行过 01/02，不想重建表的场景。
-- =====================================================================

USE exp5_news;
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS crawl_schedule (
    id             BIGINT      NOT NULL AUTO_INCREMENT,
    source_id      BIGINT      NOT NULL,
    cron           VARCHAR(80) NOT NULL COMMENT 'Spring 6 位 cron，如 0 0 3 * * ?',
    mode           VARCHAR(16) NOT NULL DEFAULT 'INCREMENTAL',
    max_pages      INT         NOT NULL DEFAULT 3,
    enabled        TINYINT     NOT NULL DEFAULT 0,
    last_run_time  DATETIME             DEFAULT NULL,
    next_run_time  DATETIME             DEFAULT NULL,
    last_task_id   BIGINT               DEFAULT NULL,
    last_status    VARCHAR(20)          DEFAULT NULL,
    created_at     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_schedule_source (source_id),
    KEY idx_schedule_due (enabled, next_run_time)
) ENGINE = InnoDB COMMENT = '新闻源定时抓取策略';

-- 为已有新闻源补默认策略（默认关闭，避免迁移后自动抓取）
INSERT IGNORE INTO crawl_schedule (source_id, cron, mode, max_pages, enabled)
SELECT id, '0 0 3 * * ?', 'INCREMENTAL', 3, 0
FROM news_source
WHERE deleted = 0;
