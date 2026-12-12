package com.zhj.cloud.user.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * @brief 用户服务安全配置
 *
 * 只有"重置密码"需要 BCrypt，因此同样只引 spring-security-crypto。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Configuration
public class UserSecurityConfig {

    /**
     * @brief 密码编码器（cost=10，与 auth 服务签发的库内密文兼容）
     * @return 编码器
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
