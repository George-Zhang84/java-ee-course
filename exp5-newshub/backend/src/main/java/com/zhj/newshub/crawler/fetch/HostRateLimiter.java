package com.zhj.newshub.crawler.fetch;

import com.google.common.util.concurrent.RateLimiter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 按域名令牌桶限速。
 *
 * <p>单站 QPS 取全局上限与源配置的较小值；已存在的限速器只允许调低，
 * 不允许后续请求把速率调高，避免一个“宽松”的源把整个域名打满。
 * 图片等静态资源使用独立桶，与页面请求分开计数。
 */
@Slf4j
@Component
public class HostRateLimiter {

    private final Map<String, RateLimiter> pageLimiters = new ConcurrentHashMap<>();
    private final Map<String, RateLimiter> assetLimiters = new ConcurrentHashMap<>();

    public void acquirePage(String url, double qps) {
        acquire(pageLimiters, UrlNormalizer.host(url), qps);
    }

    public void acquireAsset(String url, double qps) {
        acquire(assetLimiters, UrlNormalizer.host(url), qps);
    }

    private void acquire(Map<String, RateLimiter> limiters, String host, double qps) {
        if (host == null || host.isBlank()) {
            return;
        }
        double safeQps = Math.max(0.1, qps);
        RateLimiter limiter = limiters.computeIfAbsent(host, h -> RateLimiter.create(safeQps));
        synchronized (limiter) {
            if (limiter.getRate() > safeQps) {
                limiter.setRate(safeQps);
            }
        }
        double waited = limiter.acquire();
        if (waited > 1.0) {
            log.debug("限速等待 host={} wait={}s", host, String.format("%.2f", waited));
        }
    }
}
