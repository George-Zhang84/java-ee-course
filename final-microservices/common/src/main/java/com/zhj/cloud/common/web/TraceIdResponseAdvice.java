package com.zhj.cloud.common.web;

import com.zhj.cloud.common.result.Result;
import org.slf4j.MDC;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

/**
 * @brief 统一响应体 traceId 回填
 *
 * 业务正常返回时 {@code Result.ok(...)} 里没有 traceId，但前端排查问题、
 * 用户报障时都靠它定位，因此在这里从 MDC 取一次统一填上，
 * 与实验四"每个响应都带 traceId"的契约保持一致。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@RestControllerAdvice
public class TraceIdResponseAdvice implements ResponseBodyAdvice<Object> {

    @Override
    public boolean supports(MethodParameter returnType,
                            Class<? extends org.springframework.http.converter.HttpMessageConverter<?>> converterType) {
        return true;
    }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType selectedContentType,
                                  Class<? extends org.springframework.http.converter.HttpMessageConverter<?>> selectedConverterType,
                                  ServerHttpRequest request, ServerHttpResponse response) {
        if (body instanceof Result<?> result && result.getTraceId() == null) {
            result.setTraceId(MDC.get("traceId"));
        }
        return body;
    }
}
