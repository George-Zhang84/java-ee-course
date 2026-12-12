package com.zhj.cloud.gateway.config;

import com.zhj.cloud.common.config.SecurityProperties;
import com.zhj.cloud.common.security.InternalSigner;
import com.zhj.cloud.common.security.JwtUtils;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * @brief 网关安全组件装配
 *
 * 网关是唯一同时持有"JWT 校验能力"与"内部签名能力"的进程：
 * 前者用于识别用户，后者用于让下游相信网关转发的身份头。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Configuration
@EnableConfigurationProperties(SecurityProperties.class)
public class GatewaySecurityConfig {

    /**
     * @brief JWT 校验工具
     * @param properties 安全配置
     * @return 工具实例
     */
    @Bean
    public JwtUtils jwtUtils(SecurityProperties properties) {
        return new JwtUtils(properties.getJwt().getSecret(), properties.getJwt().getExpireSeconds());
    }

    /**
     * @brief 内部签名器
     * @param properties 安全配置
     * @return 签名器实例
     */
    @Bean
    public InternalSigner internalSigner(SecurityProperties properties) {
        return new InternalSigner(properties.getInternal().getSecret(),
                properties.getInternal().getMaxSkewSeconds());
    }
}
