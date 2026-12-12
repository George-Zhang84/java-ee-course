package com.zhj.cloud.user;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * @brief 用户服务启动类
 *
 * <p>职责：用户资料、信用分、用户管理、角色权限、审计查询。
 * 余额不属于本服务（B4 迁移到 wallet 后通过 Feign 汇总），
 * 看板聚合在 B6 之后接入 order / product 的统计接口。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@SpringBootApplication
@EnableDiscoveryClient
@EnableFeignClients(basePackages = "com.zhj.cloud.user.client")
@MapperScan("com.zhj.cloud.user.mapper")
public class UserApplication {

    public static void main(String[] args) {
        SpringApplication.run(UserApplication.class, args);
    }
}
