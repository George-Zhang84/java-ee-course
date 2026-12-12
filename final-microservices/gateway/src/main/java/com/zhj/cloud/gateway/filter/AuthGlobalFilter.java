package com.zhj.cloud.gateway.filter;

import com.zhj.cloud.common.constant.SecurityHeaders;
import com.zhj.cloud.common.result.ResultCode;
import com.zhj.cloud.common.security.InternalSigner;
import com.zhj.cloud.common.security.JwtUtils;
import com.zhj.cloud.common.security.LoginUser;
import com.zhj.cloud.common.security.TokenBlacklist;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * @brief 网关全局鉴权过滤器
 *
 * 认证只在网关做一次，向下游只传递"已认证结论"：
 * <ul>
 *   <li>解析 {@code Authorization: Bearer <JWT>}，取用户、角色、权限码；</li>
 *   <li>非白名单请求无有效令牌 → 直接返回 401，不再转发；</li>
 *   <li>白名单请求即使令牌过期也放行（匿名浏览），避免游客被过期令牌挡住；</li>
 *   <li>转发前<b>先剥离</b>客户端可能伪造的身份头，再注入真实身份与内部签名。</li>
 * </ul>
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Component
public class AuthGlobalFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(AuthGlobalFilter.class);

    /** @brief 需要剥离的客户端可伪造头 */
    private static final List<String> FORGED_HEADERS = List.of(
            SecurityHeaders.USER_ID,
            SecurityHeaders.USERNAME,
            SecurityHeaders.ROLES,
            SecurityHeaders.PERMISSIONS,
            SecurityHeaders.TIMESTAMP,
            SecurityHeaders.NONCE,
            SecurityHeaders.SIGNATURE,
            SecurityHeaders.CLIENT_IP);

    private final JwtUtils jwtUtils;
    private final InternalSigner signer;
    private final TokenBlacklist tokenBlacklist;

    public AuthGlobalFilter(JwtUtils jwtUtils, InternalSigner signer, TokenBlacklist tokenBlacklist) {
        this.jwtUtils = jwtUtils;
        this.signer = signer;
        this.tokenBlacklist = tokenBlacklist;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        String method = request.getMethod().name();

        // 预检请求交给 CorsWebFilter 处理
        if ("OPTIONS".equalsIgnoreCase(method)) {
            return chain.filter(exchange);
        }

        String token = extractToken(request);
        // 先查黑名单（本地缓存命中率高），再解析令牌；退出登录的令牌在这里被拦住
        if (token != null && tokenBlacklist.isRevoked(token)) {
            log.debug("令牌已吊销 path={}", path);
            return GatewayErrorWriter.write(exchange, HttpStatus.UNAUTHORIZED,
                    ResultCode.UNAUTHORIZED, "登录已失效，请重新登录");
        }
        LoginUser user = token == null ? null : jwtUtils.parseQuietly(token);
        // 用户级失效：管理员重置密码 / 禁用账号 / 改角色权限、或用户自己改密后，之前签发的令牌全部作废
        if (user != null && tokenBlacklist.isInvalidatedByUser(user.getUserId(), user.getIssuedAt())) {
            log.debug("令牌早于用户失效时间 path={} userId={}", path, user.getUserId());
            return GatewayErrorWriter.write(exchange, HttpStatus.UNAUTHORIZED,
                    ResultCode.UNAUTHORIZED, "登录状态已失效，请重新登录");
        }

        if (user == null && !isPublic(method, path)) {
            String message = token == null ? "未登录，请先登录" : "登录已过期，请重新登录";
            log.debug("鉴权拒绝 path={} hasToken={}", path, token != null);
            return GatewayErrorWriter.write(exchange, HttpStatus.UNAUTHORIZED, ResultCode.UNAUTHORIZED, message);
        }

        ServerHttpRequest.Builder builder = request.mutate();
        builder.headers((HttpHeaders headers) -> FORGED_HEADERS.forEach(headers::remove));
        builder.header(SecurityHeaders.CLIENT_IP, resolveClientIp(request));

        if (user != null) {
            long timestamp = InternalSigner.nowMillis();
            String nonce = InternalSigner.newNonce();
            String roles = String.join(",", user.getRoles());
            String permissions = String.join(",", user.getPermissions());
            String signature = signer.sign(method, path, user.getUserId(), timestamp, nonce, roles, permissions);

            builder.header(SecurityHeaders.USER_ID, String.valueOf(user.getUserId()));
            builder.header(SecurityHeaders.USERNAME, nullToEmpty(user.getUsername()));
            builder.header(SecurityHeaders.ROLES, roles);
            builder.header(SecurityHeaders.PERMISSIONS, permissions);
            builder.header(SecurityHeaders.TIMESTAMP, String.valueOf(timestamp));
            builder.header(SecurityHeaders.NONCE, nonce);
            builder.header(SecurityHeaders.SIGNATURE, signature);
        }

        return chain.filter(exchange.mutate().request(builder.build()).build());
    }

    /**
     * @brief 识别客户端真实 IP
     *
     * 只有直连地址是本机或内网（即 nginx 等反向代理）时，才采信代理写入的 {@code X-Real-IP}；
     * 公网直连时一律用 TCP 对端地址。客户端自己伪造的 {@code X-Forwarded-For} 不再被任何服务读取。
     *
     * @param request 请求
     * @return 客户端 IP，无法识别时返回 unknown
     */
    static String resolveClientIp(ServerHttpRequest request) {
        java.net.InetSocketAddress remote = request.getRemoteAddress();
        java.net.InetAddress address = remote == null ? null : remote.getAddress();
        String peer = address == null ? "unknown" : address.getHostAddress();
        boolean trustedProxy = address != null
                && (address.isLoopbackAddress() || address.isSiteLocalAddress());
        if (trustedProxy) {
            String realIp = request.getHeaders().getFirst("X-Real-IP");
            if (realIp != null && realIp.matches("^[0-9A-Fa-f:.]{2,45}$")) {
                return realIp;
            }
        }
        return peer;
    }

    /**
     * @brief 判断是否公开接口（无需登录）
     *
     * 刻意按"方法 + 精确路径/正则"判断，而不是简单 {@code /api/products/**}，
     * 因为 {@code /api/products/mine} 属于"我的商品"，必须登录。
     *
     * @param method HTTP 方法
     * @param path 请求路径
     * @return 公开返回 true
     */
    private boolean isPublic(String method, String path) {
        // 只放行健康检查，其余 actuator 端点即使被误暴露也需要登录
        if ("/actuator/health".equals(path) || path.startsWith("/actuator/health/")) {
            return true;
        }
        // 商品图片是公开资源，未登录也要能看
        if (path.startsWith("/uploads/")) {
            return true;
        }
        boolean get = "GET".equalsIgnoreCase(method);
        boolean post = "POST".equalsIgnoreCase(method);

        if (post && ("/api/auth/login".equals(path) || "/api/auth/register".equals(path))) {
            return true;
        }
        if (get && "/api/auth/ping".equals(path)) {
            return true;
        }
        if (get) {
            if ("/api/products".equals(path)) {
                return true;
            }
            if (path.matches("^/api/products/\\d+$") || path.matches("^/api/products/\\d+/reviews$")) {
                return true;
            }
            if (path.equals("/api/categories") || path.startsWith("/api/categories/")) {
                return true;
            }
        }
        return false;
    }

    /**
     * @brief 从 Authorization 头中取令牌
     * @param request 请求
     * @return 令牌字符串，未携带返回 null
     */
    private String extractToken(ServerHttpRequest request) {
        String header = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (header == null || header.isBlank()) {
            return null;
        }
        if (header.startsWith(SecurityHeaders.BEARER_PREFIX)) {
            return header.substring(SecurityHeaders.BEARER_PREFIX.length()).trim();
        }
        return null;
    }

    /**
     * @brief null 转空串（Header 不允许 null 值）
     * @param value 原值
     * @return 非 null 字符串
     */
    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    @Override
    public int getOrder() {
        // TraceIdFilter 是 HIGHEST_PRECEDENCE，这里紧随其后
        return Ordered.HIGHEST_PRECEDENCE + 10;
    }
}
