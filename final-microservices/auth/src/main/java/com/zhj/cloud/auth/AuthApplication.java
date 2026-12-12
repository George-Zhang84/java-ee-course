package com.zhj.cloud.auth;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * @brief 认证服务启动类
 *
 * <p>职责：登录、注册、令牌签发与吊销、权限码查询、登录日志。
 * 只读 user_db 的账号与 RBAC 表；对用户资料的写操作归 user 服务。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@SpringBootApplication
@EnableDiscoveryClient
@EnableFeignClients(basePackages = "com.zhj.cloud.auth.client")
@MapperScan("com.zhj.cloud.auth.mapper")
public class AuthApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuthApplication.class, args);
    }
}
