package com.zhj.cloud.common.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * @brief 接口级权限声明
 *
 * 标在 Controller 类或方法上，由 {@code PermissionInterceptor} 在进入业务逻辑前校验。
 * 与实验四的 {@code @PreAuthorize} 等价，但去掉了 Spring Security 依赖：
 * 权限来自网关校验令牌后注入的 {@code X-Permissions}，下游不再查库。
 *
 * <p>示例：
 * <pre>
 * &#64;RequirePermission("user:manage")
 * &#64;PutMapping("/users/{id}/status")
 * public Result&lt;Void&gt; changeStatus(...) { ... }
 * </pre>
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Documented
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequirePermission {

    /** @brief 需要的权限码，如 user:manage、role:manage */
    String[] value();

    /** @brief 多权限码的组合方式，默认全部满足 */
    Logical logical() default Logical.AND;

    /**
     * @brief 组合方式
     */
    enum Logical {
        /** @brief 必须同时具备所有权限码 */
        AND,
        /** @brief 具备任意一个即可 */
        OR
    }
}
