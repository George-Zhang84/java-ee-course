-- =====================================================================
-- 02-seed.sql —— 初始化分类、重庆大学新闻源、演示账号
-- 可重复执行：全部使用 ON DUPLICATE KEY UPDATE 保证幂等。
-- 账号：admin / Admin@123456（管理员）  demo / Demo@123456（普通用户）
-- 生产环境务必修改密码与 JWT_SECRET。
-- =====================================================================

USE exp5_news;
SET NAMES utf8mb4;
-- 容器 MySQL 默认 UTC，种子数据必须显式 +08:00，否则后台显示时间会少 8 小时
SET time_zone = '+08:00';

INSERT INTO news_category (id, code, name, color, description, sort_order, enabled)
VALUES (1, 'focus', '焦点新闻', '#A6192E', '学校重要会议、重大成果与核心动态', 10, 1),
       (2, 'comprehensive', '综合新闻', '#1F4E79', '教学、科研、交流、校园活动等综合资讯', 20, 1),
       (3, 'media', '媒体重大', '#8A6D3B', '主流媒体对重庆大学的报道', 30, 1)
ON DUPLICATE KEY UPDATE name       = VALUES(name),
                        color      = VALUES(color),
                        description= VALUES(description),
                        sort_order = VALUES(sort_order),
                        enabled    = VALUES(enabled),
                        updated_at = NOW();

-- 重庆大学官网“重大新闻”三个栏目。
-- 三个源共用一套 VSB 模板，但所有选择器/分页/限速都在库里，换站点只改配置。
INSERT INTO news_source (id, name, code, category_id, home_url, list_url, charset,
                         list_item_selector, title_selector, link_selector, date_selector,
                         article_url_regex, next_page_selector, date_pattern,
                         content_selector, content_title_selector, content_date_selector,
                         content_source_regex, qps, max_pages, enabled, sort_order, remark)
VALUES (1, '重庆大学 · 焦点新闻', 'cqu-focus', 1,
        'https://www.cqu.edu.cn', 'https://www.cqu.edu.cn/zdxw/jdxw.htm', 'UTF-8',
        'ul.jl-list1 > li', '.tit', 'a.con', '.date span:first-child',
        '^https?://www[.]cqu[.]edu[.]cn/info/[0-9]+/[0-9]+[.]htm$',
        '.pagebar .p_next a', 'yyyy.MM.dd',
        '#vsb_content', 'h1.tit', '.info span:first-child',
        '来源[：:]([^ ，。；]{1,60})', 1.00, 3, 1, 10, '重庆大学官网焦点新闻，列表 15 条/页'),
       (2, '重庆大学 · 综合新闻', 'cqu-comprehensive', 2,
        'https://www.cqu.edu.cn', 'https://www.cqu.edu.cn/zdxw/zhxw.htm', 'UTF-8',
        'ul.jl-list1 > li', '.tit', 'a.con', '.date span:first-child',
        '^https?://www[.]cqu[.]edu[.]cn/info/[0-9]+/[0-9]+[.]htm$',
        '.pagebar .p_next a', 'yyyy.MM.dd',
        '#vsb_content', 'h1.tit', '.info span:first-child',
        '来源[：:]([^ ，。；]{1,60})', 1.00, 3, 1, 20, '重庆大学官网综合新闻，列表 15 条/页'),
       (3, '重庆大学 · 媒体重大', 'cqu-media', 3,
        'https://www.cqu.edu.cn', 'https://www.cqu.edu.cn/zdxw/mtzd.htm', 'UTF-8',
        'ul.jl-list1 > li', '.tit', 'a.con', '.date span:first-child',
        '^https?://www[.]cqu[.]edu[.]cn/info/[0-9]+/[0-9]+[.]htm$',
        '.pagebar .p_next a', 'yyyy.MM.dd',
        '#vsb_content', 'h1.tit', '.info span:first-child',
        '来源[：:]([^ ，。；]{1,60})', 1.00, 3, 1, 30, '重庆大学官网媒体重大，列表 15 条/页')
ON DUPLICATE KEY UPDATE name                   = VALUES(name),
                        category_id            = VALUES(category_id),
                        home_url               = VALUES(home_url),
                        list_url               = VALUES(list_url),
                        charset                = VALUES(charset),
                        list_item_selector     = VALUES(list_item_selector),
                        title_selector         = VALUES(title_selector),
                        link_selector          = VALUES(link_selector),
                        date_selector          = VALUES(date_selector),
                        article_url_regex      = VALUES(article_url_regex),
                        next_page_selector     = VALUES(next_page_selector),
                        date_pattern           = VALUES(date_pattern),
                        content_selector       = VALUES(content_selector),
                        content_title_selector = VALUES(content_title_selector),
                        content_date_selector  = VALUES(content_date_selector),
                        content_source_regex   = VALUES(content_source_regex),
                        qps                    = VALUES(qps),
                        max_pages              = VALUES(max_pages),
                        enabled                = VALUES(enabled),
                        sort_order             = VALUES(sort_order),
                        remark                 = VALUES(remark),
                        updated_at             = NOW();

-- BCrypt(10) 密文，明文见文件头注释。
INSERT INTO sys_user (id, username, password, nickname, email, role, status)
VALUES (1, 'admin', '$2a$10$r8wKzdE8XVZ2t1uSYOc45ugKhL9QbUn4q/k5cM7fmIGBYz4uTSh0i',
        '平台管理员', 'admin@newshub.local', 'ADMIN', 1),
       (2, 'demo', '$2a$10$qgA7vF0IBtYIWv86FMTORepKP4dYbdMs1a4wj2M4BcZd7R49UEIqS',
        '演示用户', 'demo@newshub.local', 'USER', 1)
ON DUPLICATE KEY UPDATE password = VALUES(password),
                        nickname = VALUES(nickname),
                        email    = VALUES(email),
                        role     = VALUES(role),
                        status   = VALUES(status),
                        updated_at = NOW();

-- 默认定时策略：每天 03:00 增量，默认关闭；可在后台“定时任务”页启用和修改 cron
INSERT IGNORE INTO crawl_schedule (source_id, cron, mode, max_pages, enabled)
VALUES (1, '0 0 3 * * ?', 'INCREMENTAL', 3, 0),
       (2, '0 0 3 * * ?', 'INCREMENTAL', 3, 0),
       (3, '0 0 3 * * ?', 'INCREMENTAL', 3, 0);
