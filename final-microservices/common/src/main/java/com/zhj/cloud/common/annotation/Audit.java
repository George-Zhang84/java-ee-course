package com.zhj.cloud.common.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * @brief 操作审计声明
 *
 * 标在需要留痕的写接口上，由各服务的切面在方法返回后记录"谁、在哪个模块、做了什么"。
 * 审计数据最终落到 user_db.audit_log，供管理端查询。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Audit {

    /** @brief 业务模块，如"用户"、"商品" */
    String module();

    /** @brief 动作描述，如"启禁用用户" */
    String action();

    /** @brief 是否记录入参摘要（涉及密码的接口应设为 false） */
    boolean saveParams() default true;
}
