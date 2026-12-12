package com.zhj.cloud.common.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhj.cloud.common.annotation.RequirePermission;
import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.common.result.ResultCode;
import com.zhj.cloud.common.security.LoginUser;
import com.zhj.cloud.common.security.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * @brief 接口级权限拦截器
 *
 * 在进入 Controller 之前检查 {@link RequirePermission} 声明：
 * 未登录返回 401，有身份但缺少权限码返回 403（业务码 1003）。
 *
 * <p>放在拦截器而不是 AOP，原因有二：
 * <ul>
 *   <li>不需要引入 aop starter，依赖更少；</li>
 *   <li>拦截器能直接拿到请求与响应对象，输出错误体更自然。</li>
 * </ul>
 *
 * <p>只拦截 {@code /api/**}；{@code /internal/**} 由内部签名保护，不参与权限码校验。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public class PermissionInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(PermissionInterceptor.class);

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        RequirePermission annotation = handlerMethod.getMethodAnnotation(RequirePermission.class);
        if (annotation == null) {
            annotation = AnnotatedElementUtils.findMergedAnnotation(
                    handlerMethod.getBeanType(), RequirePermission.class);
        }
        if (annotation == null) {
            return true;
        }

        LoginUser user = UserContext.get();
        if (user == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                    ResultCode.UNAUTHORIZED.getCode(), "未登录，请先登录");
            return false;
        }

        boolean granted = annotation.logical() == RequirePermission.Logical.AND
                ? Arrays.stream(annotation.value()).allMatch(user::hasPermission)
                : Arrays.stream(annotation.value()).anyMatch(user::hasPermission);

        if (!granted) {
            log.info("权限不足 userId={} required={} path={}", user.getUserId(),
                    Arrays.toString(annotation.value()), request.getRequestURI());
            writeError(response, HttpServletResponse.SC_FORBIDDEN,
                    ResultCode.FORBIDDEN.getCode(), "没有权限执行该操作");
            return false;
        }
        return true;
    }

    /**
     * @brief 输出统一 JSON 错误体
     * @param response 响应
     * @param status HTTP 状态码
     * @param code 业务码
     * @param message 提示
     * @throws Exception 写响应失败
     */
    private void writeError(HttpServletResponse response, int status, int code, String message)
            throws Exception {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        Result<Void> body = Result.<Void>fail(code, message).withTraceId(MDC.get("traceId"));
        response.getWriter().write(MAPPER.writeValueAsString(body));
    }
}
