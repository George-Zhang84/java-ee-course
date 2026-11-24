package com.zhj.newshub.crawler.parse;

/**
 * 页面结构不符合配置（站点改版、选择器写错）。
 */
public class CrawlParseException extends Exception {

    public CrawlParseException(String message) {
        super(message);
    }

    public CrawlParseException(String message, Throwable cause) {
        super(message, cause);
    }
}
