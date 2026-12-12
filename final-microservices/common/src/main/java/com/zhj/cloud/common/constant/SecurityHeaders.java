package com.zhj.cloud.common.constant;

/**
 * @brief 网关与下游服务之间约定的请求头名称
 *
 * 所有身份信息都由网关在鉴权通过后注入，下游只信任带内部签名的请求；
 * 客户端自行携带的同名头会在网关被剥离，防止越权伪造。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public final class SecurityHeaders {

    /** @brief 链路追踪号，网关生成并逐级透传 */
    public static final String TRACE_ID = "X-Trace-Id";

    /** @brief 已认证用户 id（字符串形式的数字） */
    public static final String USER_ID = "X-User-Id";

    /** @brief 用户名 */
    public static final String USERNAME = "X-Username";

    /** @brief 角色码，多个以英文逗号分隔，如 USER,SELLER */
    public static final String ROLES = "X-Roles";

    /** @brief 权限码，多个以英文逗号分隔，如 product:publish,order:pay */
    public static final String PERMISSIONS = "X-Permissions";

    /** @brief 签名时间戳（epoch 毫秒），用于防重放的时间窗校验 */
    public static final String TIMESTAMP = "X-Timestamp";

    /** @brief 一次性随机串，配合时间戳降低重放风险 */
    public static final String NONCE = "X-Nonce";

    /** @brief HMAC-SHA256 签名值（十六进制小写） */
    public static final String SIGNATURE = "X-Signature";

    /** @brief 网关识别出的客户端 IP（客户端自带的同名头会被网关剥离） */
    public static final String CLIENT_IP = "X-Client-IP";

    /** @brief 请求头中的令牌前缀 */
    public static final String BEARER_PREFIX = "Bearer ";

    private SecurityHeaders() {
        throw new IllegalStateException("常量类禁止实例化");
    }
}
