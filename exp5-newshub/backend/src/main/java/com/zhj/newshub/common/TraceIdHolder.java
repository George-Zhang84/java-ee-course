package com.zhj.newshub.common;

import org.slf4j.MDC;

/**
 * traceId 存取。请求线程由 {@link TraceIdFilter} 写入，异步线程由
 * MdcTaskDecorator 复制父线程上下文，保证跨线程日志可串联。
 */
public final class TraceIdHolder {

    public static final String MDC_KEY = "traceId";

    private TraceIdHolder() {
    }

    public static String current() {
        String traceId = MDC.get(MDC_KEY);
        return traceId == null ? "-" : traceId;
    }

    public static void set(String traceId) {
        MDC.put(MDC_KEY, traceId);
    }

    public static void clear() {
        MDC.remove(MDC_KEY);
    }
}
