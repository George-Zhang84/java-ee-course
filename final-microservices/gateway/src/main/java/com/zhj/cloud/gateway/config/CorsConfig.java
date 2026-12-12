package com.zhj.cloud.gateway.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsWebFilter;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

/**
 * @brief 网关跨域配置
 *
 * 前端开发服务器（5173）与网关（8080）不同源，必须由网关统一放行。
 * 允许的来源由 {@code trade.cors.allowed-origins}（环境变量 {@code CORS_ALLOWED_ORIGINS}）配置，
 * 默认只放行本机开发地址。携带凭证时不能用 {@code *}，否则任意网站都能带着用户身份跨域调用。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Configuration
public class CorsConfig {

    /**
     * @brief 注册响应式跨域过滤器
     * @param allowedOrigins 允许的来源列表（逗号分隔）
     * @return 跨域过滤器
     */
    @Bean
    public CorsWebFilter corsWebFilter(
            @Value("${trade.cors.allowed-origins:http://localhost:5173,http://127.0.0.1:5173,http://localhost,http://127.0.0.1}")
            String[] allowedOrigins) {
        CorsConfiguration config = new CorsConfiguration();
        for (String origin : allowedOrigins) {
            if (origin != null && !origin.isBlank()) {
                config.addAllowedOrigin(origin.trim());
            }
        }
        config.addAllowedHeader("*");
        config.addAllowedMethod("*");
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return new CorsWebFilter(source);
    }
}
