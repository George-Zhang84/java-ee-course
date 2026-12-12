package com.zhj.cloud.notify.controller;

import com.zhj.cloud.common.result.Result;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/** 内部诊断接口，见 auth 模块同名类的说明。 */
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
