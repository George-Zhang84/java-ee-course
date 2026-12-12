package com.zhj.cloud.common.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhj.cloud.common.constant.SecurityHeaders;
import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.common.result.ResultCode;
import com.zhj.cloud.common.security.InternalSigner;
import com.zhj.cloud.common.security.LoginUser;
import com.zhj.cloud.common.security.UserContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * @brief 身份与链路上下文过滤器：traceId 注入 + 内部签名校验 + 用户上下文还原
 *
 * 每个请求按以下优先级处理：
 * <ol>
 *   <li>生成或沿用 traceId，写入 MDC 与响应头，供日志检索；</li>
 *   <li>路径含 {@code ;}、{@code //}、点段或可疑编码：直接 400（防止前缀判断被绕过）；</li>
 *   <li>{@code /actuator/**} 直接放行（健康检查不能被鉴权挡住）；</li>
 *   <li>带 {@code X-Signature} 的请求：校验 HMAC 与时间窗，通过后把身份头还原成 {@link LoginUser}；</li>
 *   <li>不带签名但访问 {@code /internal/**}：拒绝（内部接口只能由网关或服务间签名调用）；</li>
 *   <li>其余请求：视为匿名，<b>不读取</b>任何身份头，客户端伪造 {@code X-User-Id} 无效。</li>
 * </ol>
 *
 * <p>类名刻意不叫 RequestContextFilter：Spring Boot 的 WebMvcAutoConfiguration
 * 已经注册了同名 Bean，重名会导致启动失败。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public class IdentityContextFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(IdentityContextFilter.class);

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final String MDC_TRACE_ID = "traceId";

    /** @brief 合法 traceId：1~64 位字母、数字或短横线（防日志注入） */
    private static final java.util.regex.Pattern TRACE_ID_PATTERN =
            java.util.regex.Pattern.compile("^[A-Za-z0-9-]{1,64}$");

    private final InternalSigner signer;

    public IdentityContextFilter(InternalSigner signer) {
        this.signer = signer;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String traceId = request.getHeader(SecurityHeaders.TRACE_ID);
        if (traceId == null || !TRACE_ID_PATTERN.matcher(traceId).matches()) {
            traceId = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        }
        MDC.put(MDC_TRACE_ID, traceId);
        response.setHeader(SecurityHeaders.TRACE_ID, traceId);

        try {
            String path = request.getRequestURI();
            // 先拒绝有歧义的路径，再做前缀判断：否则 /internal;x/ping 这类写法
            // 会绕过 startsWith("/internal/")，而 Spring MVC 仍把它路由到内部接口
            if (isAmbiguousPath(path)) {
                log.warn("拒绝有歧义的请求路径 uri={} traceId={}", path, traceId);
                writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                        ResultCode.PARAM_ERROR.getCode(), "请求路径不合法");
                return;
            }
            if (path.equals("/actuator") || path.startsWith("/actuator/")) {
                chain.doFilter(request, response);
                return;
            }

            String signature = request.getHeader(SecurityHeaders.SIGNATURE);
            if (signature != null && !signature.isBlank()) {
                Long userId = parseLong(request.getHeader(SecurityHeaders.USER_ID));
                long timestamp = parseLong(request.getHeader(SecurityHeaders.TIMESTAMP), 0L);
                String nonce = request.getHeader(SecurityHeaders.NONCE);
                boolean valid = signer.verify(request.getMethod(), path, userId, timestamp, nonce, signature);
                if (!valid) {
                    log.warn("内部签名校验失败 path={} method={} userId={} ts={} nonce={} sig={} traceId={}",
                            path, request.getMethod(), userId, timestamp, nonce,
                            signature.length() > 8 ? signature.substring(0, 8) : signature, traceId);
                    writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                            ResultCode.INVALID_SIGNATURE.getCode(), "请求签名无效或已过期");
                    return;
                }
                UserContext.set(LoginUser.builder()
                        .userId(userId)
                        .username(request.getHeader(SecurityHeaders.USERNAME))
                        .roles(splitToSet(request.getHeader(SecurityHeaders.ROLES)))
                        .permissions(splitToSet(request.getHeader(SecurityHeaders.PERMISSIONS)))
                        .build());
            } else if (path.startsWith("/internal/")) {
                writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                        ResultCode.UNAUTHORIZED.getCode(), "内部接口必须携带有效签名");
                return;
            }

            chain.doFilter(request, response);
        } finally {
            UserContext.clear();
            MDC.remove(MDC_TRACE_ID);
        }
    }

    /**
     * @brief 判断请求路径是否存在歧义写法
     *
     * 下列写法在容器 / Spring MVC 解析后可能指向与原始字符串不同的路径，统一拒绝：
     * <ul>
     *   <li>{@code ;}：路径参数（matrix 参数），Spring 匹配时会剥掉；</li>
     *   <li>{@code //}、{@code /./}、{@code /../} 及结尾的 {@code /.}、{@code /..}；</li>
     *   <li>编码后的 {@code . / \ ; %}（{@code %2e %2f %5c %3b %25}），防止二次解码绕过；</li>
     *   <li>反斜杠。</li>
     * </ul>
     * 本系统所有接口路径都不需要这些字符，拒绝不会误伤正常请求。
     *
     * @param uri 原始请求 URI（未解码）
     * @return 有歧义返回 true
     */
    static boolean isAmbiguousPath(String uri) {
        if (uri == null || uri.isEmpty() || uri.charAt(0) != '/') {
            return true;
        }
        if (uri.indexOf(';') >= 0 || uri.indexOf('\\') >= 0 || uri.contains("//")) {
            return true;
        }
        String lower = uri.toLowerCase(java.util.Locale.ROOT);
        if (lower.contains("%2e") || lower.contains("%2f") || lower.contains("%5c")
                || lower.contains("%3b") || lower.contains("%25")) {
            return true;
        }
        return lower.contains("/./") || lower.contains("/../")
                || lower.endsWith("/.") || lower.endsWith("/..");
    }

    /**
     * @brief 输出统一 JSON 错误体
     * @param response 响应对象
     * @param status HTTP 状态码
     * @param code 业务错误码
     * @param message 提示信息
     * @throws IOException 写响应失败
     */
    private void writeError(HttpServletResponse response, int status, int code, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        Result<Void> body = Result.<Void>fail(code, message).withTraceId(MDC.get(MDC_TRACE_ID));
        response.getWriter().write(MAPPER.writeValueAsString(body));
    }

    /**
     * @brief 逗号分隔字符串转集合
     * @param raw 原始请求头值
     * @return 非 null 集合
     */
    private Set<String> splitToSet(String raw) {
        Set<String> result = new LinkedHashSet<>();
        if (raw != null && !raw.isBlank()) {
            Arrays.stream(raw.split(","))
                    .map(String::trim)
                    .filter(item -> !item.isEmpty())
                    .forEach(result::add);
        }
        return result;
    }

    /**
     * @brief 解析 Long，失败返回 null
     * @param raw 原始字符串
     * @return 解析结果或 null
     */
    private Long parseLong(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(raw.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    /**
     * @brief 解析 Long，失败返回默认值
     * @param raw 原始字符串
     * @param defaultValue 默认值
     * @return 解析结果或默认值
     */
    private long parseLong(String raw, long defaultValue) {
        Long value = parseLong(raw);
        return value == null ? defaultValue : value;
    }
}
