package com.zhj.cloud.common.config;

import com.zhj.cloud.common.security.InternalSigner;
import com.zhj.cloud.common.web.GlobalExceptionHandler;
import com.zhj.cloud.common.web.IdentityContextFilter;
import com.zhj.cloud.common.web.PermissionInterceptor;
import com.zhj.cloud.common.web.TraceIdResponseAdvice;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * @brief 公共 Web 能力自动装配
 *
 * 只在 Servlet 环境下生效：Gateway 是 WebFlux（{@code ReactiveWebApplication}），
 * 不会被装配，从而避免把它拉进 Spring MVC 的世界。
 *
 * <p>装配内容：内部签名器、身份上下文过滤器（traceId + 签名校验）、全局异常处理器。
 * 各业务服务只要依赖 common 即自动获得，无需重复写配置。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@EnableConfigurationProperties(SecurityProperties.class)
public class CommonWebAutoConfiguration {

    /**
     * @brief 内部签名器（网关与各服务共享同一密钥）
     * @param properties 安全配置
     * @return 签名器实例
     */
    @Bean
    @ConditionalOnMissingBean
    public InternalSigner internalSigner(SecurityProperties properties) {
        return new InternalSigner(properties.getInternal().getSecret(),
                properties.getInternal().getMaxSkewSeconds());
    }

    /**
     * @brief 注册身份上下文过滤器
     *
     * 顺序放在最前，保证后续所有组件（含日志切面）都能拿到 traceId 与用户上下文。
     * Bean 名加 {@code trade} 前缀，避免与 Spring Boot 内置的 {@code requestContextFilter} 冲突。
     *
     * @param signer 内部签名器
     * @return 过滤器注册对象
     */
    @Bean
    public FilterRegistrationBean<IdentityContextFilter> tradeIdentityContextFilter(InternalSigner signer) {
        FilterRegistrationBean<IdentityContextFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new IdentityContextFilter(signer));
        registration.addUrlPatterns("/*");
        registration.setName("tradeIdentityContextFilter");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        return registration;
    }

    /**
     * @brief 全局异常处理器
     * @return 处理器实例
     */
    @Bean
    @ConditionalOnMissingBean
    public GlobalExceptionHandler globalExceptionHandler() {
        return new GlobalExceptionHandler();
    }

    /**
     * @brief 统一响应体 traceId 回填
     * @return 响应体增强器
     */
    @Bean
    @ConditionalOnMissingBean
    public TraceIdResponseAdvice traceIdResponseAdvice() {
        return new TraceIdResponseAdvice();
    }

    /**
     * @brief 统一 MVC 配置：JSON UTF-8 + 接口级权限拦截器
     *
     * @return MVC 配置器
     */
    @Bean
    public WebMvcConfigurer tradeWebMvcConfigurer() {
        return new WebMvcConfigurer() {
            @Override
            public void extendMessageConverters(List<HttpMessageConverter<?>> converters) {
                converters.stream()
                        .filter(MappingJackson2HttpMessageConverter.class::isInstance)
                        .forEach(converter -> ((MappingJackson2HttpMessageConverter) converter)
                                .setDefaultCharset(StandardCharsets.UTF_8));
            }

            @Override
            public void addInterceptors(InterceptorRegistry registry) {
                // 只拦 /api/**：/internal/** 由内部签名保护，不需要权限码
                registry.addInterceptor(new PermissionInterceptor())
                        .addPathPatterns("/api/**");
            }
        };
    }
}
