package com.zhj.cloud.common.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @brief 安全相关配置（JWT 与内部签名）
 *
 * 开发环境在 application.yml 中给出占位值，生产环境必须通过环境变量
 * {@code JWT_SECRET} 与 {@code INTERNAL_SIGN_SECRET} 覆盖，密钥不得进入代码库。
 *
 * <p>示例：
 * <pre>
 * trade:
 *   security:
 *     jwt:
 *       secret: ${JWT_SECRET:dev-only-change-me-32bytes-minimum}
 *       expire-seconds: ${JWT_EXPIRE:7200}
 *     internal:
 *       secret: ${INTERNAL_SIGN_SECRET:dev-only-internal-sign-secret}
 *       max-skew-seconds: 300
 * </pre>
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@ConfigurationProperties(prefix = "trade.security")
public class SecurityProperties {

    /** @brief JWT 配置 */
    private Jwt jwt = new Jwt();

    /** @brief 服务间内部签名配置 */
    private Internal internal = new Internal();

    /**
     * @brief JWT 签发与校验参数
     */
    @Data
    public static class Jwt {

        /** @brief 签名密钥，HS256 要求至少 32 字节 */
        private String secret = "dev-only-jwt-secret-key-please-change-32bytes";

        /** @brief 令牌有效期（秒），默认 2 小时，与实验四保持一致 */
        private long expireSeconds = 7200L;
    }

    /**
     * @brief 内部调用签名参数
     */
    @Data
    public static class Internal {

        /** @brief 内部签名密钥，网关与各服务共享 */
        private String secret = "dev-only-internal-sign-secret-please-change";

        /** @brief 允许的时钟偏移（秒），超出即判定为过期请求 */
        private long maxSkewSeconds = 300L;
    }
}
