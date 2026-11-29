-- =====================================================================
-- 实验五 · 重大新闻聚合平台 NewsHub
-- 01-schema.sql —— 数据库与表结构（MySQL 8.0+，utf8mb4）
--
-- 设计原则：
--   1. 抓取配置参数化：news_source 保存 CSS 选择器、分页规则、限速等，
--      新增学院/交叉创新中心站点时只加一行配置，不改代码。
--   2. 抓取任务可恢复：crawl_task 存任务级进度，crawl_item 存单 URL 状态，
--      中断后只重跑 PENDING/FAILED 的条目。
--   3. 新闻幂等：news.url_md5 唯一索引 + INSERT ... ON DUPLICATE KEY UPDATE，
--      重复抓取不会产生重复新闻。
--   4. 所有时间由应用层显式写入（Asia/Shanghai），不依赖容器时区。
-- =====================================================================

CREATE DATABASE IF NOT EXISTS exp5_news
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

USE exp5_news;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS sys_audit_log;
DROP TABLE IF EXISTS favorite;
DROP TABLE IF EXISTS news_image;
DROP TABLE IF EXISTS news;
DROP TABLE IF EXISTS crawl_log;
DROP TABLE IF EXISTS crawl_item;
DROP TABLE IF EXISTS crawl_schedule;
DROP TABLE IF EXISTS crawl_task;
DROP TABLE IF EXISTS news_source;
DROP TABLE IF EXISTS news_category;
DROP TABLE IF EXISTS sys_user;

SET FOREIGN_KEY_CHECKS = 1;

-- ---------------------------------------------------------------------
-- 用户：角色只有 USER / ADMIN 两种，够用且避免过度设计 RBAC
-- ---------------------------------------------------------------------
CREATE TABLE sys_user (
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    username        VARCHAR(50)  NOT NULL COMMENT '登录名',
    password        VARCHAR(100) NOT NULL COMMENT 'BCrypt 密文',
    nickname        VARCHAR(50)  NOT NULL DEFAULT '' COMMENT '昵称',
    email           VARCHAR(100)          DEFAULT NULL COMMENT '邮箱',
    role            VARCHAR(20)  NOT NULL DEFAULT 'USER' COMMENT 'USER / ADMIN',
    status          TINYINT      NOT NULL DEFAULT 1 COMMENT '1 启用 0 禁用',
    last_login_time DATETIME              DEFAULT NULL COMMENT '最近登录时间',
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted         TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_username (username),
    KEY idx_user_role (role)
) ENGINE = InnoDB COMMENT = '系统用户';

-- ---------------------------------------------------------------------
-- 新闻分类：与新闻源解耦，一个分类可以挂多个源
-- ---------------------------------------------------------------------
CREATE TABLE news_category (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    code        VARCHAR(32)  NOT NULL COMMENT '英文编码，前端路由/参数使用',
    name        VARCHAR(50)  NOT NULL COMMENT '中文名称',
    color       VARCHAR(20)  NOT NULL DEFAULT '#A6192E' COMMENT '主题色',
    description VARCHAR(200)          DEFAULT NULL,
    sort_order  INT          NOT NULL DEFAULT 0,
    enabled     TINYINT      NOT NULL DEFAULT 1,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_category_code (code)
) ENGINE = InnoDB COMMENT = '新闻分类';

-- ---------------------------------------------------------------------
-- 新闻源：参数化抓取的核心配置
-- 列表页通过“下一页选择器”顺序发现，不依赖站点页码规律；
-- 若站点没有下一页链接，可用 page_url_template（{page} 占位）兜底。
-- ---------------------------------------------------------------------
CREATE TABLE news_source (
    id                        BIGINT       NOT NULL AUTO_INCREMENT,
    name                      VARCHAR(100) NOT NULL COMMENT '新闻源名称',
    code                      VARCHAR(50)  NOT NULL COMMENT '唯一编码',
    category_id               BIGINT       NOT NULL COMMENT '所属分类',
    home_url                  VARCHAR(500) NOT NULL COMMENT '站点首页',
    list_url                  VARCHAR(500) NOT NULL COMMENT '列表页入口',
    charset                   VARCHAR(20)  NOT NULL DEFAULT 'UTF-8' COMMENT '页面编码，可被 meta 探测覆盖',
    list_item_selector        VARCHAR(200) NOT NULL DEFAULT 'ul.jl-list1 > li' COMMENT '列表项选择器',
    title_selector            VARCHAR(200) NOT NULL DEFAULT '.tit' COMMENT '列表标题选择器',
    link_selector             VARCHAR(200) NOT NULL DEFAULT 'a.con' COMMENT '列表链接选择器',
    date_selector             VARCHAR(200) NOT NULL DEFAULT '.date span:first-child' COMMENT '列表日期选择器',
    summary_selector          VARCHAR(200)          DEFAULT NULL COMMENT '列表摘要选择器（可选）',
    article_url_regex         VARCHAR(300)          DEFAULT NULL COMMENT '可选，只抓匹配的详情链接（过滤外链/导航）',
    next_page_selector        VARCHAR(200) NOT NULL DEFAULT '.pagebar .p_next a' COMMENT '下一页选择器',
    page_url_template         VARCHAR(500)          DEFAULT NULL COMMENT '分页模板，{page} 从 2 开始',
    date_pattern              VARCHAR(50)  NOT NULL DEFAULT 'yyyy.MM.dd' COMMENT '日期解析格式',
    content_selector          VARCHAR(200) NOT NULL DEFAULT '#vsb_content' COMMENT '详情正文选择器',
    content_title_selector    VARCHAR(200) NOT NULL DEFAULT 'h1.tit' COMMENT '详情标题选择器',
    content_date_selector     VARCHAR(200) NOT NULL DEFAULT '.info span:first-child' COMMENT '详情日期选择器',
    content_source_regex     VARCHAR(200) NOT NULL DEFAULT '来源[：:]([^ ，。；]{1,60})' COMMENT '来源提取正则',
    qps                       DECIMAL(4, 2) NOT NULL DEFAULT 1.00 COMMENT '该源页面上限 QPS（与全局限速取小）',
    max_pages                 INT          NOT NULL DEFAULT 3 COMMENT '单次任务默认最大页数',
    enabled                   TINYINT      NOT NULL DEFAULT 1,
    sort_order                INT          NOT NULL DEFAULT 0,
    remark                    VARCHAR(500)          DEFAULT NULL,
    config_version            INT          NOT NULL DEFAULT 1,
    created_at                DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at                DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted                   TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_source_code (code),
    KEY idx_source_category (category_id),
    KEY idx_source_enabled (enabled)
) ENGINE = InnoDB COMMENT = '新闻源（爬虫参数配置）';

-- ---------------------------------------------------------------------
-- 新闻主表
-- url_md5 是去重的最终防线：即使内存去重失效、多线程并发写入，
-- 唯一索引也能保证一条新闻只入库一次。
-- ---------------------------------------------------------------------
CREATE TABLE news (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    source_id      BIGINT       NOT NULL,
    category_id    BIGINT       NOT NULL,
    title          VARCHAR(300) NOT NULL,
    url            VARCHAR(1000) NOT NULL,
    url_md5        CHAR(32)     NOT NULL COMMENT '规范化 URL 的 MD5',
    summary        VARCHAR(500)          DEFAULT NULL,
    content_html   MEDIUMTEXT COMMENT '已做 XSS 白名单清洗的正文 HTML',
    content_text   MEDIUMTEXT COMMENT '纯文本，用于搜索/摘要/字数',
    cover_image    VARCHAR(1000)         DEFAULT NULL COMMENT '本地化封面路径',
    author         VARCHAR(100)          DEFAULT NULL,
    origin         VARCHAR(100)          DEFAULT NULL COMMENT '来源媒体',
    publish_time   DATETIME              DEFAULT NULL,
    crawl_time     DATETIME              DEFAULT NULL,
    word_count     INT          NOT NULL DEFAULT 0,
    view_count     INT          NOT NULL DEFAULT 0,
    favorite_count INT          NOT NULL DEFAULT 0,
    status         TINYINT      NOT NULL DEFAULT 1 COMMENT '1 上线 0 下线',
    content_hash   CHAR(32)              DEFAULT NULL COMMENT '正文摘要，用于识别内容变更',
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_news_url_md5 (url_md5),
    KEY idx_news_category_publish (category_id, publish_time),
    KEY idx_news_publish (publish_time),
    KEY idx_news_source (source_id),
    KEY idx_news_hot (view_count, publish_time)
) ENGINE = InnoDB COMMENT = '新闻';

-- ---------------------------------------------------------------------
-- 图片本地化记录：origin_url 唯一，多个新闻引用同一张图时只存一份
-- ---------------------------------------------------------------------
CREATE TABLE news_image (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    news_id      BIGINT        NOT NULL,
    origin_url   VARCHAR(1000) NOT NULL,
    url_md5      CHAR(32)      NOT NULL,
    local_path   VARCHAR(500)  NOT NULL COMMENT '形如 /uploads/news/202611/xxxx.jpg',
    file_size    BIGINT        NOT NULL DEFAULT 0,
    content_type VARCHAR(100)           DEFAULT NULL,
    status       TINYINT       NOT NULL DEFAULT 1 COMMENT '1 成功 0 失败（保留原链）',
    created_at   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_image_url_md5 (url_md5),
    KEY idx_image_news (news_id)
) ENGINE = InnoDB COMMENT = '新闻图片本地化';

-- ---------------------------------------------------------------------
-- 抓取任务
-- ---------------------------------------------------------------------

-- ---------------------------------------------------------------------
-- 定时抓取策略：每个新闻源最多一条；next_run_time 由应用计算后落库
-- ---------------------------------------------------------------------
CREATE TABLE crawl_schedule (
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
CREATE TABLE crawl_task (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    task_no          VARCHAR(48)  NOT NULL COMMENT '任务编号，日志检索用',
    source_id        BIGINT       NOT NULL,
    source_name      VARCHAR(100) NOT NULL COMMENT '快照，源被改名后仍可追溯',
    category_id      BIGINT                DEFAULT NULL,
    mode             VARCHAR(16)  NOT NULL COMMENT 'FULL / INCREMENTAL / RETRY',
    trigger_type     VARCHAR(16)  NOT NULL COMMENT 'MANUAL / SCHEDULED / RESUME',
    status           VARCHAR(16)  NOT NULL DEFAULT 'PENDING'
        COMMENT 'PENDING / RUNNING / SUCCESS / PARTIAL / FAILED / CANCELED / STOPPED',
    max_pages        INT          NOT NULL DEFAULT 3,
    total_pages      INT          NOT NULL DEFAULT 0,
    total_urls       INT          NOT NULL DEFAULT 0,
    fetched_count    INT          NOT NULL DEFAULT 0,
    parsed_count     INT          NOT NULL DEFAULT 0,
    inserted_count   INT          NOT NULL DEFAULT 0,
    updated_count    INT          NOT NULL DEFAULT 0,
    skipped_count    INT          NOT NULL DEFAULT 0,
    failed_count     INT          NOT NULL DEFAULT 0,
    image_count      INT          NOT NULL DEFAULT 0,
    start_time       DATETIME(3)           DEFAULT NULL,
    end_time         DATETIME(3)           DEFAULT NULL,
    duration_ms      BIGINT                DEFAULT NULL,
    checkpoint_page  INT          NOT NULL DEFAULT 0 COMMENT '已完成的列表页码，断点续爬依据',
    retry_of_task_id BIGINT                DEFAULT NULL,
    operator_id      BIGINT                DEFAULT NULL,
    operator_name    VARCHAR(50)           DEFAULT NULL,
    error_msg        VARCHAR(1000)         DEFAULT NULL,
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_task_no (task_no),
    KEY idx_task_status (status),
    KEY idx_task_source_created (source_id, created_at),
    KEY idx_task_created (created_at)
) ENGINE = InnoDB COMMENT = '抓取任务';

-- ---------------------------------------------------------------------
-- 任务条目：每个 URL 一行，是断点续爬/失败重试的最小单位
-- ---------------------------------------------------------------------
CREATE TABLE crawl_item (
    id          BIGINT        NOT NULL AUTO_INCREMENT,
    task_id     BIGINT        NOT NULL,
    source_id   BIGINT        NOT NULL,
    page_no     INT           NOT NULL DEFAULT 1,
    url         VARCHAR(1000) NOT NULL,
    url_md5     CHAR(32)      NOT NULL,
    title_guess VARCHAR(300)           DEFAULT NULL,
    status      VARCHAR(16)   NOT NULL DEFAULT 'PENDING'
        COMMENT 'PENDING / FETCHING / PARSING / SUCCESS / SKIPPED / FAILED',
    retry_count INT           NOT NULL DEFAULT 0,
    http_status INT                    DEFAULT NULL,
    error_msg   VARCHAR(1000)          DEFAULT NULL,
    duration_ms BIGINT                 DEFAULT NULL,
    created_at  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    finished_at DATETIME(3)            DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_item_task_url (task_id, url_md5),
    KEY idx_item_task_status (task_id, status),
    KEY idx_item_url (url_md5)
) ENGINE = InnoDB COMMENT = '抓取任务条目';

-- ---------------------------------------------------------------------
-- 抓取日志：按 taskId 串起来，便于演示“日志带 taskId”
-- ---------------------------------------------------------------------
CREATE TABLE crawl_log (
    id          BIGINT        NOT NULL AUTO_INCREMENT,
    task_id     BIGINT        NOT NULL,
    item_id     BIGINT                 DEFAULT NULL,
    level       VARCHAR(8)    NOT NULL DEFAULT 'INFO' COMMENT 'INFO / WARN / ERROR',
    stage       VARCHAR(16)   NOT NULL COMMENT 'LIST / FETCH / PARSE / IMAGE / STORE / TASK',
    message     VARCHAR(2000) NOT NULL,
    url         VARCHAR(1000)          DEFAULT NULL,
    http_status INT                    DEFAULT NULL,
    duration_ms BIGINT                 DEFAULT NULL,
    created_at  DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_log_task_created (task_id, created_at),
    KEY idx_log_level (level)
) ENGINE = InnoDB COMMENT = '抓取日志';

-- ---------------------------------------------------------------------
-- 收藏：user_id + news_id 唯一，重复收藏用幂等 SQL 处理
-- ---------------------------------------------------------------------
CREATE TABLE favorite (
    id         BIGINT   NOT NULL AUTO_INCREMENT,
    user_id    BIGINT   NOT NULL,
    news_id    BIGINT   NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_favorite_user_news (user_id, news_id),
    KEY idx_favorite_news (news_id),
    KEY idx_favorite_user_created (user_id, created_at)
) ENGINE = InnoDB COMMENT = '新闻收藏';

-- ---------------------------------------------------------------------
-- 管理端审计日志：参数化配置可被修改，必须留痕
-- ---------------------------------------------------------------------
CREATE TABLE sys_audit_log (
    id         BIGINT        NOT NULL AUTO_INCREMENT,
    user_id    BIGINT                 DEFAULT NULL,
    username   VARCHAR(50)            DEFAULT NULL,
    action     VARCHAR(50)   NOT NULL COMMENT 'CREATE_SOURCE / UPDATE_SOURCE / START_TASK ...',
    target     VARCHAR(100)           DEFAULT NULL,
    detail     VARCHAR(1000)          DEFAULT NULL,
    ip         VARCHAR(64)            DEFAULT NULL,
    created_at DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_audit_user_created (user_id, created_at),
    KEY idx_audit_action (action)
) ENGINE = InnoDB COMMENT = '管理端审计日志';
