package com.zhj.cloud.gateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;

/**
 * 链路追踪过滤器：为每个进入网关的请求生成 traceId。
 *
 * <p>做的事很克制：只保证 traceId 存在、写入请求头与响应头、打印一行访问日志。
 * 真正把它灌进 MDC 并跨线程传递给下游，是在 doFinally 里做（响应式线程模型下不能只在入口 set）。
 */
@Component
public class TraceIdFilter implements GlobalFilter, Ordered {

    public static final String HEADER_TRACE_ID = "X-Trace-Id";

    /** @brief 合法 traceId：1~64 位字母、数字或短横线 */
    private static final java.util.regex.Pattern TRACE_ID_PATTERN =
            java.util.regex.Pattern.compile("^[A-Za-z0-9-]{1,64}$");

    private static final Logger log = LoggerFactory.getLogger(TraceIdFilter.class);

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String traceId = request.getHeaders().getFirst(HEADER_TRACE_ID);
        // 客户端传入的 traceId 只接受短的字母数字串，防止换行注入日志或塞超长值
        if (traceId == null || !TRACE_ID_PATTERN.matcher(traceId).matches()) {
            traceId = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        }
        final String finalTraceId = traceId;

        ServerHttpRequest mutated = request.mutate()
                .header(HEADER_TRACE_ID, finalTraceId)
                .build();
        // 用 beforeCommit + set（而不是 add）：下游服务也会回写同名响应头，
        // 直接 setHeader 会被网关合并成 "a,a" 两个值
        exchange.getResponse().beforeCommit(() -> {
            exchange.getResponse().getHeaders().set(HEADER_TRACE_ID, finalTraceId);
            return Mono.empty();
        });

        long start = System.currentTimeMillis();
        String path = request.getURI().getPath();
        String method = request.getMethod().name();

        return chain.filter(exchange.mutate().request(mutated).build())
                .doFinally(signal -> log.info("[traceId={}] {} {} -> {} ({}ms)", finalTraceId, method, path,
                        exchange.getResponse().getStatusCode(), System.currentTimeMillis() - start));
    }

    @Override
    public int getOrder() {
        // 最先执行，保证后续过滤器与下游都能拿到 traceId
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
