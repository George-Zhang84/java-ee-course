package com.zhj.cloud.auth.controller;

import com.zhj.cloud.common.result.Result;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 内部诊断接口：B0 骨架阶段用于验证「服务已启动 / 网关路由可达 / traceId 透传」。
 *
 * <p>该接口不在网关的路由白名单内（网关只转发 /api/**），因此不会暴露给外部。
 * 后续各服务的 Feign 探活也复用它。
 */
@RestController
@RequestMapping("/internal")
public class DiagnosticsController {

    @Value("${spring.application.name}")
    private String appName;

    @Value("${server.port}")
    private String port;

    @GetMapping("/ping")
    public Result<Map<String, Object>> ping(HttpServletRequest request) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("service", appName);
        body.put("port", port);
        body.put("time", OffsetDateTime.now().toString());
        body.put("traceId", request.getHeader("X-Trace-Id"));
        return Result.ok(body);
    }
}
