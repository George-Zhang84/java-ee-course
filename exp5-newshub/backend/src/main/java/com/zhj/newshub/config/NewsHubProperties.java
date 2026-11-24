package com.zhj.newshub.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * 业务参数总配置，前缀 {@code newshub}。
 *
 * <p>这里放的是“框架级默认值”；新闻源自身的 CSS 选择器、分页规则等
 * 放在 {@code news_source} 表里，做到“换站点不改代码、重启最小化”。
 */
@Data
@ConfigurationProperties(prefix = "newshub")
public class NewsHubProperties {

    private Jwt jwt = new Jwt();
    private Cors cors = new Cors();
    private Crawl crawl = new Crawl();
    private Scheduler scheduler = new Scheduler();
    /** 热榜缓存秒数 */
    private long hotCacheSeconds = 60;

    @Data
    public static class Jwt {
        /** HS256 密钥，至少 32 字节 */
        private String secret;
        /** 令牌有效期（秒） */
        private long expireSeconds = 7200;
    }

    @Data
    public static class Cors {
        private List<String> allowedOrigins = new ArrayList<>();
    }

    @Data
    public static class Scheduler {
        private boolean enabled = false;
        private String cron = "0 0 3 * * ?";
        private int maxPages = 2;
    }

    @Data
    public static class Crawl {
        private boolean enabled = true;
        /** 启动后自动跑一轮增量（默认关闭） */
        private boolean autoStart = false;
        private String userAgent = "NewsHubBot/1.0";
        private int connectTimeoutMs = 5000;
        private int readTimeoutMs = 15000;
        private long maxPageBytes = 8L * 1024 * 1024;
        private int maxRetries = 2;
        private long retryBackoffMs = 800;
        /** 单域名页面 QPS 上限 */
        private double pageQps = 1.0;
        /** 图片等静态资源的 QPS 上限 */
        private double assetQps = 4.0;
        private int defaultMaxPages = 3;
        private int hardMaxPages = 50;
        private long taskTimeoutMinutes = 30;
        private boolean imageLocalize = true;
        private int maxImagesPerArticle = 4;
        private long imageMaxBytes = 2 * 1024 * 1024;
        private String imageStoreDir = "./data/news-images";
        private String imageUrlPrefix = "/uploads/news";
        /** 解析失败时保存原始 HTML 的目录，便于回溯站点改版 */
        private String failedHtmlDir = "./data/failed-html";
        /** 是否允许抓取内网/回环地址（默认拒绝，防 SSRF） */
        private boolean allowPrivateHosts = false;
        /** 增量模式连续命中多少条已存在新闻后停止翻页 */
        private int incrementalExistingThreshold = 15;
        /** 任务进度落库间隔（毫秒） */
        private long progressFlushMs = 2000;
        private Pools pools = new Pools();
    }

    @Data
    public static class Pools {
        private Pool list = new Pool(2, 4, 50);
        private Pool fetch = new Pool(4, 8, 200);
        /** core/max 为 0 时按 CPU 核数推导 */
        private Pool parse = new Pool(0, 0, 500);
        private Pool image = new Pool(2, 4, 200);
        private Pool task = new Pool(2, 4, 20);
    }

    @Data
    public static class Pool {
        private int coreSize;
        private int maxSize;
        private int queueCapacity;

        public Pool() {
        }

        public Pool(int coreSize, int maxSize, int queueCapacity) {
            this.coreSize = coreSize;
            this.maxSize = maxSize;
            this.queueCapacity = queueCapacity;
        }
    }
}
