package com.zhj.cloud.common.web;

import com.zhj.cloud.common.security.InternalSigner;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * @brief IdentityContextFilter 路径歧义校验测试
 *
 * 复现并回归 {@code /internal;x/ping} 绕过内部签名的问题，以及签名请求的重放拦截。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
class IdentityContextFilterTest {

    private static final InternalSigner SIGNER =
            new InternalSigner("unit-test-internal-sign-secret-32bytes", 300);

    /**
     * @brief 歧义写法全部识别为非法
     */
    @Test
    void ambiguousPathsAreRejected() {
        for (String uri : new String[]{
                "/internal;x/ping", "/internal/;/ping", "//internal/ping", "/x/../internal/ping",
                "/internal/./ping", "/x/..", "/%2e%2e/internal/ping", "/internal%2Fping",
                "/internal%3bx/ping", "/a\\b", "/%252e", "", "internal/ping"}) {
            assertTrue(IdentityContextFilter.isAmbiguousPath(uri), uri);
        }
    }

    /**
     * @brief 正常业务路径不受影响
     */
    @Test
    void normalPathsPass() {
        for (String uri : new String[]{
                "/internal/ping", "/api/products/3", "/uploads/2026-12-12/a.png",
                "/api/products/%E4%B9%A6", "/actuator/health", "/api/admin/dashboard/trend"}) {
            assertFalse(IdentityContextFilter.isAmbiguousPath(uri), uri);
        }
    }

    /**
     * @brief 无签名携带分号访问内部接口：返回 400，且不会进入后续链路
     * @throws Exception 过滤器异常
     */
    @Test
    void semicolonBypassIsBlocked() throws Exception {
        IdentityContextFilter filter = new IdentityContextFilter(SIGNER);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/internal;x/ping");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertEquals(400, response.getStatus());
        assertNull(chain.getRequest(), "请求不应继续向下传递");
    }

    /**
     * @brief 无签名访问内部接口：仍然 401
     * @throws Exception 过滤器异常
     */
    @Test
    void unsignedInternalIsUnauthorized() throws Exception {
        IdentityContextFilter filter = new IdentityContextFilter(SIGNER);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/internal/ping");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertEquals(401, response.getStatus());
        assertNull(chain.getRequest());
    }

    /**
     * @brief 同一条签名请求第二次提交：被当作重放拒绝
     * @throws Exception 过滤器异常
     */
    @Test
    void replayedNonceIsRejected() throws Exception {
        IdentityContextFilter filter = new IdentityContextFilter(SIGNER);
        long ts = InternalSigner.nowMillis();
        String nonce = InternalSigner.newNonce();
        String sig = SIGNER.sign("GET", "/internal/ping", 3L, ts, nonce, "USER", "");

        MockHttpServletResponse first = send(filter, ts, nonce, sig);
        MockHttpServletResponse second = send(filter, ts, nonce, sig);

        assertEquals(200, first.getStatus());
        assertEquals(401, second.getStatus());
    }

    /**
     * @brief 构造并发送一条签名请求
     * @param filter 过滤器
     * @param ts 时间戳
     * @param nonce 随机串
     * @param sig 签名
     * @return 响应
     * @throws Exception 过滤器异常
     */
    private MockHttpServletResponse send(IdentityContextFilter filter, long ts, String nonce, String sig)
            throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/internal/ping");
        request.addHeader("X-User-Id", "3");
        request.addHeader("X-Roles", "USER");
        request.addHeader("X-Permissions", "");
        request.addHeader("X-Timestamp", String.valueOf(ts));
        request.addHeader("X-Nonce", nonce);
        request.addHeader("X-Signature", sig);
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }
}
