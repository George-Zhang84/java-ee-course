package com.zhj.cloud.file;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * @brief 文件服务启动类
 *
 * <p>职责：图片上传、静态访问、删除。不连数据库、不依赖 Redis，
 * 是整个系统里最轻的一个服务（-Xmx160m 足够）。
 *
 * <p>为什么单独拆：上传是 IO 密集 + 安全敏感（类型/大小/路径穿越）的能力，
 * 与商品业务无关；独立后存储后端可以从本地磁盘平滑换成 MinIO/OSS，业务服务无需改动。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@SpringBootApplication
@EnableDiscoveryClient
public class FileApplication {

    public static void main(String[] args) {
        SpringApplication.run(FileApplication.class, args);
    }
}
