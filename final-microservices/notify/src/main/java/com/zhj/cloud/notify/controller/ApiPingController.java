package com.zhj.cloud.notify.controller;

import com.zhj.cloud.common.result.Result;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/** 网关路由探针：验证 /api/notifications/** → trade-notify 的路由。 */
@RestController
public class ApiPingController {

    @Value("${spring.application.name}")
    private String appName;

    @GetMapping("/api/notifications/ping")
    public Result<Map<String, Object>> ping() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("service", appName);
        body.put("via", "gateway");
        return Result.ok(body);
    }
}
