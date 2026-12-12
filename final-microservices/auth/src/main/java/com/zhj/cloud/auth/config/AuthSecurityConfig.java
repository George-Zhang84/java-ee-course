package com.zhj.cloud.auth.config;

import com.zhj.cloud.common.config.SecurityProperties;
import com.zhj.cloud.common.security.JwtUtils;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * @brief 认证服务安全组件装配
 *
 * 只引 {@code spring-security-crypto}（BCrypt 实现），不引整套 Spring Security：
 * 微服务里认证由网关统一处理，服务内没有过滤器链，没必要背上几百 MB 的安全框架。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Configuration
@EnableConfigurationProperties(SecurityProperties.class)
public class AuthSecurityConfig {

    /**
     * @brief JWT 签发与校验工具
     * @param properties 安全配置
     * @return 工具实例
     */
    @Bean
    public JwtUtils jwtUtils(SecurityProperties properties) {
        return new JwtUtils(properties.getJwt().getSecret(), properties.getJwt().getExpireSeconds());
    }

    /**
     * @brief 密码编码器（BCrypt cost=10，与实验四库中的密文兼容）
     * @return 编码器
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
