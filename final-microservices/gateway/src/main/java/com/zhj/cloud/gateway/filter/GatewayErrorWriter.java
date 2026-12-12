package com.zhj.cloud.gateway.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.common.result.ResultCode;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;

/**
 * @brief 网关统一错误输出
 *
 * 网关在鉴权失败时不能把请求交给下游（下游根本没有这个请求），
 * 因此必须自己写出与业务服务一致的 {@code Result} JSON，前端才能统一处理。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public final class GatewayErrorWriter {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private GatewayErrorWriter() {
        throw new IllegalStateException("工具类禁止实例化");
    }

    /**
     * @brief 输出错误响应
     * @param exchange 当前请求交换对象
     * @param status HTTP 状态码
     * @param resultCode 业务错误码
     * @param message 提示信息
     * @return 响应完成信号
     */
    public static Mono<Void> write(ServerWebExchange exchange, HttpStatus status,
                                   ResultCode resultCode, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String traceId = exchange.getRequest().getHeaders().getFirst("X-Trace-Id");
        Result<Void> body = Result.<Void>fail(resultCode, message).withTraceId(traceId);
        try {
            byte[] bytes = MAPPER.writeValueAsString(body).getBytes(StandardCharsets.UTF_8);
            DataBuffer buffer = response.bufferFactory().wrap(bytes);
            return response.writeWith(Mono.just(buffer));
        } catch (Exception ex) {
            return response.setComplete();
        }
    }
}
