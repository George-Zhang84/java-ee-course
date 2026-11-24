package com.zhj.newshub.crawler.fetch;

/**
 * 文本页面抓取结果。
 */
public record FetchResult(
        int statusCode,
        String body,
        String contentType,
        String finalUrl,
        long elapsedMs,
        int byteLength,
        int attempts
) {
}
