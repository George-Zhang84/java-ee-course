package com.zhj.newshub.crawler.fetch;

/**
 * 二进制资源（图片）抓取结果，不做字符解码。
 */
public record BinaryPage(
        int statusCode,
        byte[] body,
        String contentType,
        String finalUrl,
        long elapsedMs,
        int attempts
) {
}
