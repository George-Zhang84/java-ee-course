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
import static org.mockito.Mockito.mock;

/**
 * @brief IdentityContextFilter 路径歧义校验测试
 *
 * 复现并回归 {@code /internal;x/ping} 绕过内部签名的问题。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
class IdentityContextFilterTest {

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
        IdentityContextFilter filter = new IdentityContextFilter(mock(InternalSigner.class));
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
        IdentityContextFilter filter = new IdentityContextFilter(mock(InternalSigner.class));
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/internal/ping");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertEquals(401, response.getStatus());
        assertNull(chain.getRequest());
    }
}
