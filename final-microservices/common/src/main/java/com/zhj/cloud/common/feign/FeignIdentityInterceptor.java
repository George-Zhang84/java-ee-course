package com.zhj.cloud.common.feign;

import com.zhj.cloud.common.constant.SecurityHeaders;
import com.zhj.cloud.common.security.InternalSigner;
import com.zhj.cloud.common.security.LoginUser;
import com.zhj.cloud.common.security.UserContext;
import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

import java.util.StringJoiner;

/**
 * @brief Feign 调用拦截器：透传 traceId、用户身份与内部签名
 *
 * 服务间调用同样要"自证身份"：order 调 wallet 扣款时，wallet 必须能确定
 * 这是 order 代表某个真实用户发起的，而不是随便谁直接打进来的请求。
 *
 * <p>因此这里做三件事：
 * <ol>
 *   <li>把 MDC 中的 traceId 带到下游，保证一条链路日志可串联；</li>
 *   <li>把 {@link UserContext} 中的用户与权限写入头；</li>
 *   <li>用内部密钥对"方法+路径+用户+时间+随机串+角色+权限"签名。</li>
 * </ol>
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public class FeignIdentityInterceptor implements RequestInterceptor {

    private static final Logger log = LoggerFactory.getLogger(FeignIdentityInterceptor.class);

    private final InternalSigner signer;

    public FeignIdentityInterceptor(InternalSigner signer) {
        this.signer = signer;
    }

    @Override
    public void apply(RequestTemplate template) {
        String traceId = MDC.get("traceId");
        if (traceId != null && !traceId.isBlank()) {
            template.header(SecurityHeaders.TRACE_ID, traceId);
        }

        LoginUser user = UserContext.get();
        Long userId = null;
        String roles = null;
        String permissions = null;
        if (user != null) {
            userId = user.getUserId();
            if (userId != null) {
                template.header(SecurityHeaders.USER_ID, String.valueOf(userId));
            }
            if (user.getUsername() != null) {
                template.header(SecurityHeaders.USERNAME, user.getUsername());
            }
            roles = join(user.getRoles());
            permissions = join(user.getPermissions());
            template.header(SecurityHeaders.ROLES, roles);
            template.header(SecurityHeaders.PERMISSIONS, permissions);
        }

        long timestamp = InternalSigner.nowMillis();
        String nonce = InternalSigner.newNonce();
        String signPath = resolvePath(template);
        String signature = signer.sign(template.method(), signPath, userId, timestamp, nonce,
                roles, permissions);
        log.debug("Feign 签名 path={} method={} userId={} ts={} nonce={} sig={}",
                signPath, template.method(), userId, timestamp, nonce,
                signature.substring(0, 8));
        template.header(SecurityHeaders.TIMESTAMP, String.valueOf(timestamp));
        template.header(SecurityHeaders.NONCE, nonce);
        template.header(SecurityHeaders.SIGNATURE, signature);
    }

    /**
     * @brief 解析用于签名的请求路径
     *
     * 优先从 {@code template.url()} 取完整路径（已应用 target 与客户端级 path 时可用），
     * 否则退回 {@code template.path()}。
     *
     * <p><b>约束</b>：若客户端使用了 {@code @FeignClient(path = "...")} 前缀，
     * 拦截器阶段看到的是方法级路径，会与下游不一致；因此项目约定内部接口一律写全路径，
     * 并在类注释中提示后来者。
     *
     * @param template Feign 请求模板
     * @return 用于签名的路径
     */
    private String resolvePath(RequestTemplate template) {
        String rawPath = template.path();
        String url = template.url();
        if (url != null && !url.isBlank()) {
            try {
                String parsed = java.net.URI.create(url).getPath();
                if (parsed != null && !parsed.isBlank()) {
                    return parsed;
                }
            } catch (IllegalArgumentException ignored) {
                // url 不是合法 URI 时退回原始 path
            }
        }
        return rawPath == null ? "" : rawPath;
    }

    /**
     * @brief 集合拼接为逗号分隔字符串
     * @param values 集合
     * @return 拼接结果，空集合返回空串
     */
    private String join(Iterable<String> values) {
        StringJoiner joiner = new StringJoiner(",");
        if (values != null) {
            values.forEach(joiner::add);
        }
        return joiner.toString();
    }
}
