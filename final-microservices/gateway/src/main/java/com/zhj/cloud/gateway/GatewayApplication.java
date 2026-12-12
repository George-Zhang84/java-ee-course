package com.zhj.cloud.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * 网关启动类。
 *
 * <p>注意：本模块是 WebFlux 技术栈，绝对不能引入 spring-boot-starter-web，
 * 否则启动时会报 "Spring MVC found on classpath, which is incompatible with Spring Cloud Gateway"。
 */
@SpringBootApplication
@EnableDiscoveryClient
public class GatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}
