package com.zhj.cloud.common.security;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;

/**
 * @brief 服务间内部调用签名器（HMAC-SHA256）
 *
 * 解决一个核心信任问题：下游收到 {@code X-User-Id} 时，凭什么相信它？
 * 答案是不能只凭请求头——任何人都能直接请求 8101~8107 端口伪造身份。
 * 因此网关在注入身份头的同时，用只有内部知道的密钥对"方法+路径+用户+时间戳+随机串+角色+权限"签名，
 * 下游校验签名通过才认这些头；直连服务端口的无签名请求一律降级为匿名。
 *
 * <p>签名串格式（换行分隔，便于排查）：
 * <pre>
 * METHOD + "\n" + PATH + "\n" + userId + "\n" + timestamp + "\n" + nonce
 *        + "\n" + X-Roles 原值 + "\n" + X-Permissions 原值
 * </pre>
 * 角色与权限必须进签名：否则截获一条合法请求后把 {@code X-Roles} 改成 SUPER_ADMIN 即可提权。
 * 签的是请求头<b>原始字符串</b>，发送方与校验方都不做排序，避免两边规范化不一致。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public class InternalSigner {

    private static final String ALGORITHM = "HmacSHA256";

    private final String secret;
    private final long maxSkewSeconds;

    /**
     * @brief 构造签名器
     * @param secret 内部签名密钥（网关与各服务共享）
     * @param maxSkewSeconds 允许的时钟偏移秒数，超过即判定为过期请求
     */
    public InternalSigner(String secret, long maxSkewSeconds) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("内部签名密钥不能为空");
        }
        this.secret = secret;
        this.maxSkewSeconds = maxSkewSeconds <= 0 ? 300L : maxSkewSeconds;
    }

    /**
     * @brief 计算签名
     * @param method HTTP 方法
     * @param path 请求路径（不含查询串）
     * @param userId 用户 id，匿名请求传 null
     * @param timestamp 毫秒时间戳
     * @param nonce 一次性随机串
     * @param roles X-Roles 头原值，可为 null
     * @param permissions X-Permissions 头原值，可为 null
     * @return 十六进制小写签名值
     */
    public String sign(String method, String path, Long userId, long timestamp, String nonce,
                       String roles, String permissions) {
        String payload = buildPayload(method, path, userId, timestamp, nonce, roles, permissions);
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM));
            return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("内部签名计算失败", ex);
        }
    }

    /**
     * @brief 校验签名与时间窗
     * @param method HTTP 方法
     * @param path 请求路径
     * @param userId 用户 id，可为 null
     * @param timestamp 请求携带的时间戳
     * @param nonce 请求携带的随机串
     * @param roles 请求携带的 X-Roles 原值
     * @param permissions 请求携带的 X-Permissions 原值
     * @param signature 请求携带的签名
     * @return 校验通过返回 true
     */
    public boolean verify(String method, String path, Long userId, long timestamp, String nonce,
                          String roles, String permissions, String signature) {
        if (signature == null || signature.isBlank() || nonce == null || nonce.isBlank()) {
            return false;
        }
        long now = System.currentTimeMillis();
        long skewMillis = Math.abs(now - timestamp);
        if (skewMillis > maxSkewSeconds * 1000L) {
            return false;
        }
        String expected = sign(method, path, userId, timestamp, nonce, roles, permissions);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                signature.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * @brief 签名时间窗（秒），也是 nonce 需要记住的最短时长
     * @return 秒数
     */
    public long getMaxSkewSeconds() {
        return maxSkewSeconds;
    }

    /**
     * @brief 生成一次性随机串
     * @return 32 位十六进制字符串
     */
    public static String newNonce() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    /**
     * @brief 当前毫秒时间戳
     * @return 毫秒时间戳
     */
    public static long nowMillis() {
        return System.currentTimeMillis();
    }

    /**
     * @brief 拼装待签名原文
     * @param method HTTP 方法
     * @param path 请求路径
     * @param userId 用户 id
     * @param timestamp 时间戳
     * @param nonce 随机串
     * @param roles 角色头原值
     * @param permissions 权限头原值
     * @return 待签名原文
     */
    private String buildPayload(String method, String path, Long userId, long timestamp, String nonce,
                                String roles, String permissions) {
        String normalizedMethod = method == null ? "" : method.toUpperCase();
        String normalizedPath = path == null ? "" : path;
        String normalizedUserId = userId == null ? "" : String.valueOf(userId);
        return normalizedMethod + "\n" + normalizedPath + "\n" + normalizedUserId
                + "\n" + timestamp + "\n" + nonce
                + "\n" + (roles == null ? "" : roles) + "\n" + (permissions == null ? "" : permissions);
    }
}
