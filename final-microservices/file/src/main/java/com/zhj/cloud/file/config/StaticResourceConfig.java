package com.zhj.cloud.file.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * @brief 静态资源映射：{@code /uploads/**} → 本地存储目录
 *
 * 前端 {@code <img src="/uploads/2026/12/12/xxx.jpg">} 经过网关转发到本服务的静态资源处理器。
 * 缓存 1 小时，减轻回源压力（文件名是 UUID，内容不会变）。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Configuration
@EnableConfigurationProperties(FileProperties.class)
public class StaticResourceConfig implements WebMvcConfigurer {

    private final FileProperties properties;

    public StaticResourceConfig(FileProperties properties) {
        this.properties = properties;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path root = Paths.get(properties.getUploadDir()).toAbsolutePath().normalize();
        registry.addResourceHandler(properties.getUrlPrefix() + "/**")
                .addResourceLocations(root.toUri().toString())
                .setCachePeriod(3600);
    }
}
