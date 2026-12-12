package com.zhj.cloud.common.config;

import com.zhj.cloud.common.feign.FeignIdentityInterceptor;
import feign.RequestInterceptor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

/**
 * @brief Feign 身份透传自动装配
 *
 * 仅在 classpath 中存在 OpenFeign 时生效；Gateway 不引 Feign，因此不会加载。
 * 必须排在 {@link CommonWebAutoConfiguration} 之后，因为要用到它注册的签名器。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@AutoConfiguration(after = CommonWebAutoConfiguration.class)
@ConditionalOnClass(RequestInterceptor.class)
public class CommonFeignAutoConfiguration {

    /**
     * @brief 注册 Feign 身份透传拦截器
     * @param signer 内部签名器
     * @return 拦截器实例
     */
    @Bean
    @ConditionalOnMissingBean
    public FeignIdentityInterceptor feignIdentityInterceptor(
            com.zhj.cloud.common.security.InternalSigner signer) {
        return new FeignIdentityInterceptor(signer);
    }
}
