package com.zhj.cloud.order.controller;

import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.common.security.LoginUser;
import com.zhj.cloud.common.security.UserContext;
import com.zhj.cloud.order.client.ProductClient;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * @brief 内部诊断接口（服务间调用链探针）
 *
 * 除了回显自身信息，还会通过 Feign 调一次 product 的 {@code /internal/ping}，
 * 用来验证"服务发现 → 负载均衡 → 身份/traceId/签名透传 → 统一响应体解码"整条链路。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@RestController
@RequestMapping("/internal")
public class DiagnosticsController {

    @Value("${spring.application.name}")
    private String appName;

    @Value("${server.port}")
    private String port;

    private final ProductClient productClient;

    public DiagnosticsController(ProductClient productClient) {
        this.productClient = productClient;
    }

    /**
     * @brief 探活并触发一次下游 Feign 调用
     * @param request 请求对象
     * @return 本服务信息 + 下游 product 的响应
     */
    @GetMapping("/ping")
    public Result<Map<String, Object>> ping(HttpServletRequest request) {
        LoginUser user = UserContext.get();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("service", appName);
        body.put("port", port);
        body.put("time", OffsetDateTime.now().toString());
        body.put("traceId", request.getHeader("X-Trace-Id"));
        body.put("authenticated", user != null);
        if (user != null) {
            body.put("callerUserId", user.getUserId());
        }

        try {
            Result<Map<String, Object>> downstream = productClient.ping();
            body.put("feignProduct", downstream.getData());
        } catch (Exception ex) {
            body.put("feignError", ex.getClass().getSimpleName() + ": " + ex.getMessage());
        }
        return Result.ok(body);
    }
}
