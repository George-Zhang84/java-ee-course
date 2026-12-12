package com.zhj.cloud.product;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * @brief 商品服务启动类
 *
 * <p>职责：商品发布/编辑/上下架/删除、审核、分类、收藏、浏览计数。
 * 同时向 order 服务暴露内部锁定/解锁接口（CAS {@code ON_SALE→LOCKED}），
 * 这是"一物两卖"防护的关键落点。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@SpringBootApplication
@EnableDiscoveryClient
@EnableFeignClients(basePackages = "com.zhj.cloud.product.client")
@MapperScan("com.zhj.cloud.product.mapper")
public class ProductApplication {

    public static void main(String[] args) {
        SpringApplication.run(ProductApplication.class, args);
    }
}
