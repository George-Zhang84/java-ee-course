package com.zhj.cloud.product.controller;

import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.common.security.LoginUser;
import com.zhj.cloud.common.security.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * @brief 内部诊断接口（仅服务间调用，必须带签名）
 *
 * 回显服务自身信息与"当前调用者身份"，用于验证 Feign 拦截器是否正确
 * 把用户、权限与 traceId 透传到了下游。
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

    /**
     * @brief 探活并回显调用者身份
     * @param request 请求对象
     * @return 服务名、端口、traceId 与用户信息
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
            body.put("callerRoles", user.getRoles());
        }
        return Result.ok(body);
    }
}
