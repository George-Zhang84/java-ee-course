package com.zhj.newshub.crawler.fetch;

import lombok.Getter;

/**
 * 页面抓取失败。retryable 区分“网络抖动/5xx 值得重试”和“404/403 重试无用”。
 */
@Getter
public class FetchException extends Exception {

    private final int httpStatus;
    private final boolean retryable;

    public FetchException(String message, int httpStatus, boolean retryable) {
        super(message);
        this.httpStatus = httpStatus;
        this.retryable = retryable;
    }

    public FetchException(String message, Throwable cause, boolean retryable) {
        super(message, cause);
        this.httpStatus = 0;
        this.retryable = retryable;
    }
}
