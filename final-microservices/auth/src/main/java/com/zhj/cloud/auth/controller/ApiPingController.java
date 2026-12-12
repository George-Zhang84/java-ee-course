package com.zhj.cloud.auth.controller;

import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.common.security.LoginUser;
import com.zhj.cloud.common.security.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * @brief 网关链路探针（回显网关注入的身份）
 *
 * 这是 B1 最关键的验收接口：同一个路径
 * <ul>
 *   <li>不带令牌调用 → 返回 {@code authenticated=false}（白名单放行，匿名）；</li>
 *   <li>带合法令牌调用 → 返回 {@code authenticated=true} 与用户、角色、权限码，
 *       证明"网关解析 JWT → 注入头 + 签名 → 下游验签还原"整条链路成立。</li>
 * </ul>
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@RestController
public class ApiPingController {

    @Value("${spring.application.name}")
    private String appName;

    /**
     * @brief 回显服务名、traceId 与当前身份
     * @param request 请求对象（用于读取 traceId）
     * @return 统一响应体
     */
    @GetMapping("/api/auth/ping")
    public Result<Map<String, Object>> ping(HttpServletRequest request) {
        LoginUser user = UserContext.get();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("service", appName);
        body.put("via", "gateway");
        body.put("traceId", request.getHeader("X-Trace-Id"));
        body.put("authenticated", user != null);
        if (user != null) {
            body.put("userId", user.getUserId());
            body.put("username", user.getUsername());
            body.put("roles", user.getRoles());
            body.put("permissions", user.getPermissions());
        }
        return Result.ok(body);
    }
}
