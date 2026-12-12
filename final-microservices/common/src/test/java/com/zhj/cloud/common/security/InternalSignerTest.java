package com.zhj.cloud.common.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * @brief 内部签名单元测试
 *
 * <p>签名是整套信任链的地基，一旦 verify 逻辑写松（例如漏校验时间窗、
 * 或把路径排除在签名外），下游就会重新变成"裸信任 X-User-Id"。
 * 因此这里把三条安全属性固化成测试：改动被拒、过期被拒、正常通过。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
class InternalSignerTest {

    private static final String SECRET = "unit-test-internal-sign-secret-32bytes";

    private final InternalSigner signer = new InternalSigner(SECRET, 300);

    @Test
    @DisplayName("正常签名可以通过校验")
    void validSignaturePasses() {
        long ts = InternalSigner.nowMillis();
        String nonce = InternalSigner.newNonce();
        String sig = signer.sign("POST", "/internal/wallet/deduct", 3L, ts, nonce, "USER", "order:create");
        assertTrue(signer.verify("POST", "/internal/wallet/deduct", 3L, ts, nonce, "USER", "order:create", sig));
    }

    @Test
    @DisplayName("路径被篡改后签名失效（防跨接口重放）")
    void tamperedPathIsRejected() {
        long ts = InternalSigner.nowMillis();
        String nonce = InternalSigner.newNonce();
        String sig = signer.sign("POST", "/internal/wallet/deduct", 3L, ts, nonce, "USER", "order:create");
        assertFalse(signer.verify("POST", "/internal/products/1/sold", 3L, ts, nonce, "USER", "order:create", sig));
    }

    @Test
    @DisplayName("超出时间窗的签名失效（防重放）")
    void expiredTimestampIsRejected() {
        long old = InternalSigner.nowMillis() - 301_000L;
        String nonce = InternalSigner.newNonce();
        String sig = signer.sign("GET", "/internal/users/batch", 3L, old, nonce, "USER", "");
        assertFalse(signer.verify("GET", "/internal/users/batch", 3L, old, nonce, "USER", "", sig));
    }

    @Test
    @DisplayName("角色或权限头被篡改后签名失效（防提权）")
    void tamperedRolesAreRejected() {
        long ts = InternalSigner.nowMillis();
        String nonce = InternalSigner.newNonce();
        String sig = signer.sign("GET", "/api/admin/users", 3L, ts, nonce, "USER", "order:create");
        assertFalse(signer.verify("GET", "/api/admin/users", 3L, ts, nonce, "SUPER_ADMIN", "order:create", sig));
        assertFalse(signer.verify("GET", "/api/admin/users", 3L, ts, nonce, "USER", "user:manage", sig));
    }

    @Test
    @DisplayName("空密钥直接拒绝启动")
    void blankSecretFailsFast() {
        assertThrows(IllegalStateException.class, () -> new InternalSigner("  ", 300));
    }
}
