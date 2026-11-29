package com.zhj.newshub.crawler.fetch;

import com.zhj.newshub.config.NewsHubProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 基于 java.net.http.HttpClient 的抓取器。
 *
 * <p>职责边界：只负责“发请求、拿字节、识别编码、重试”，
 * 限速与解析分别由 HostRateLimiter、SourceParser 承担，便于单测。
 */
@Slf4j
@Component
public class HttpPageFetcher {

    private static final Pattern CONTENT_TYPE_CHARSET =
            Pattern.compile("charset\\s*=\\s*[\"']?([^;\"'\\s]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern META_CHARSET =
            Pattern.compile("<meta[^>]+charset\\s*=\\s*[\"']?([a-zA-Z0-9_\\-]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern META_HTTP_EQUIV =
            Pattern.compile("http-equiv\\s*=\\s*[\"']?content-type[\"']?[^>]*content\\s*=\\s*[\"'][^\"']*charset=([a-zA-Z0-9_\\-]+)",
                    Pattern.CASE_INSENSITIVE);
    private static final int MAX_REDIRECTS = 5;

    private final NewsHubProperties properties;
    private final UrlSafetyValidator safetyValidator;
    private final HttpClient client;

    public HttpPageFetcher(NewsHubProperties properties, UrlSafetyValidator safetyValidator) {
        this.properties = properties;
        this.safetyValidator = safetyValidator;
        this.client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(properties.getCrawl().getConnectTimeoutMs()))
                // 手动跟随重定向：每一跳都要重新做 SSRF 校验
                .followRedirects(HttpClient.Redirect.NEVER)
                .version(HttpClient.Version.HTTP_1_1)
                .build();
    }

    /**
     * 抓取 HTML 并按页面编码解码。
     */
    public FetchResult fetchPage(String url, String charsetHint) throws FetchException {
        BinaryPage page = fetchPageBytes(url, "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8");
        String body = decode(page.body(), page.contentType(), charsetHint);
        return new FetchResult(page.statusCode(), body, page.contentType(), page.finalUrl(),
                page.elapsedMs(), page.body().length, page.attempts());
    }

    public FetchResult fetchPageWithRetry(String url, String charsetHint) throws FetchException {
        int maxRetries = properties.getCrawl().getMaxRetries();
        long backoff = properties.getCrawl().getRetryBackoffMs();
        FetchException last = null;
        for (int attempt = 0; attempt <= maxRetries; attempt++) {
            try {
                FetchResult result = fetchPage(url, charsetHint);
                return new FetchResult(result.statusCode(), result.body(), result.contentType(),
                        result.finalUrl(), result.elapsedMs(), result.byteLength(), attempt + 1);
            } catch (FetchException e) {
                last = e;
                if (!e.isRetryable() || attempt >= maxRetries) {
                    throw e;
                }
                sleepBackoff(backoff, attempt, url, e);
            }
        }
        throw last == null ? new FetchException("抓取失败", 0, false) : last;
    }

    /**
     * 抓取图片等二进制资源。
     */
    public BinaryPage fetchBinaryWithRetry(String url) throws FetchException {
        int maxRetries = properties.getCrawl().getMaxRetries();
        long backoff = properties.getCrawl().getRetryBackoffMs();
        FetchException last = null;
        for (int attempt = 0; attempt <= maxRetries; attempt++) {
            try {
                BinaryPage page = fetchPageBytes(url, "image/avif,image/webp,image/jpeg,image/png,image/*;q=0.8,*/*;q=0.5");
                return new BinaryPage(page.statusCode(), page.body(), page.contentType(),
                        page.finalUrl(), page.elapsedMs(), attempt + 1);
            } catch (FetchException e) {
                last = e;
                if (!e.isRetryable() || attempt >= maxRetries) {
                    throw e;
                }
                sleepBackoff(backoff, attempt, url, e);
            }
        }
        throw last == null ? new FetchException("图片抓取失败", 0, false) : last;
    }

    private BinaryPage fetchPageBytes(String url, String accept) throws FetchException {
        long start = System.currentTimeMillis();
        String currentUrl = url;
        try {
            for (int redirects = 0; ; redirects++) {
                safetyValidator.validate(currentUrl);
                HttpRequest request = HttpRequest.newBuilder(URI.create(currentUrl))
                        .timeout(Duration.ofMillis(properties.getCrawl().getReadTimeoutMs()))
                        .header("User-Agent", properties.getCrawl().getUserAgent())
                        .header("Accept", accept)
                        .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.6")
                        .GET()
                        .build();
                HttpResponse<byte[]> response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
                int status = response.statusCode();

                if (isRedirect(status)) {
                    if (redirects >= MAX_REDIRECTS) {
                        throw new FetchException("重定向次数过多 " + url, status, false);
                    }
                    String location = response.headers().firstValue("Location").orElse("");
                    if (location.isBlank()) {
                        throw new FetchException("重定向缺少 Location " + currentUrl, status, false);
                    }
                    URI next;
                    try {
                        next = URI.create(currentUrl).resolve(location);
                    } catch (IllegalArgumentException e) {
                        throw new FetchException("重定向地址非法 " + location, status, false);
                    }
                    if (next.getScheme() == null
                            || (!"http".equalsIgnoreCase(next.getScheme()) && !"https".equalsIgnoreCase(next.getScheme()))) {
                        throw new FetchException("重定向到非 http(s) 地址 " + next, status, false);
                    }
                    log.debug("跟随重定向 status={} from={} to={}", status, currentUrl, next);
                    currentUrl = next.toString();
                    continue;
                }

                long elapsed = System.currentTimeMillis() - start;
                if (status < 200 || status >= 300) {
                    throw new FetchException("HTTP " + status + " " + currentUrl, status, isRetryable(status));
                }
                byte[] body = response.body();
                long maxBytes = properties.getCrawl().getMaxPageBytes();
                if (body == null || body.length == 0) {
                    throw new FetchException("响应体为空 " + currentUrl, status, true);
                }
                if (body.length > maxBytes) {
                    throw new FetchException("响应体超过上限 " + body.length + " > " + maxBytes, status, false);
                }
                String contentType = response.headers().firstValue("Content-Type").orElse("");
                log.debug("抓取成功 status={} bytes={} elapsed={}ms url={}", status, body.length, elapsed, currentUrl);
                return new BinaryPage(status, body, contentType, currentUrl, elapsed, 1);
            }
        } catch (FetchException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FetchException("抓取被中断 " + url, e, false);
        } catch (IOException | IllegalArgumentException e) {
            throw new FetchException("网络异常 " + e.getMessage() + " " + url, e, true);
        }
    }

    private boolean isRedirect(int status) {
        return status == 301 || status == 302 || status == 303 || status == 307 || status == 308;
    }

    private void sleepBackoff(long baseBackoff, int attempt, String url, FetchException cause) throws FetchException {
        long delay = Math.min(5000, baseBackoff * (1L << attempt)) + (long) (Math.random() * 200);
        log.warn("抓取失败将重试 attempt={} delay={}ms reason={} url={}",
                attempt + 1, delay, cause.getMessage(), url);
        try {
            Thread.sleep(delay);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FetchException("重试等待被中断", e, false);
        }
    }

    private boolean isRetryable(int status) {
        return status == 408 || status == 425 || status == 429 || status >= 500;
    }

    private String decode(byte[] body, String contentType, String hint) {
        Charset charset = detectCharset(body, contentType, hint);
        String text = new String(body, charset);
        // 编码猜错时 UTF-8 会出现大量替换符，退化为 GBK 再试一次
        if (charset.equals(StandardCharsets.UTF_8)) {
            long bad = text.chars().filter(c -> c == '\uFFFD').count();
            if (bad > 20 && bad > text.length() * 0.01) {
                Charset gbk = Charset.forName("GBK");
                String gbkText = new String(body, gbk);
                long gbkBad = gbkText.chars().filter(c -> c == '\uFFFD').count();
                if (gbkBad < bad) {
                    log.info("UTF-8 解码异常，改用 GBK");
                    return gbkText;
                }
            }
        }
        return text;
    }

    private Charset detectCharset(byte[] body, String contentType, String hint) {
        if (body.length >= 3 && (body[0] & 0xFF) == 0xEF && (body[1] & 0xFF) == 0xBB && (body[2] & 0xFF) == 0xBF) {
            return StandardCharsets.UTF_8;
        }
        if (contentType != null) {
            Matcher matcher = CONTENT_TYPE_CHARSET.matcher(contentType);
            if (matcher.find()) {
                Charset charset = safeCharset(matcher.group(1));
                if (charset != null) {
                    return charset;
                }
            }
        }
        String head = new String(body, 0, Math.min(body.length, 4096), StandardCharsets.ISO_8859_1);
        Matcher meta = META_CHARSET.matcher(head);
        if (meta.find()) {
            Charset charset = safeCharset(meta.group(1));
            if (charset != null) {
                return charset;
            }
        }
        Matcher equiv = META_HTTP_EQUIV.matcher(head);
        if (equiv.find()) {
            Charset charset = safeCharset(equiv.group(1));
            if (charset != null) {
                return charset;
            }
        }
        Charset hintCharset = safeCharset(hint);
        return hintCharset == null ? StandardCharsets.UTF_8 : hintCharset;
    }

    private Charset safeCharset(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        String normalized = name.trim().toLowerCase(Locale.ROOT);
        if ("gb2312".equals(normalized) || "gbk".equals(normalized) || "gb18030".equals(normalized)) {
            return Charset.forName("GB18030");
        }
        try {
            return Charset.isSupported(normalized) ? Charset.forName(normalized) : null;
        } catch (Exception e) {
            return null;
        }
    }
}
