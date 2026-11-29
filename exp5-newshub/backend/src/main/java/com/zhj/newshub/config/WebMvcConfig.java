package com.zhj.newshub.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;

/**
 * 把本地化后的新闻图片目录映射为静态资源：/uploads/news/**。
 */
@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    private final NewsHubProperties properties;
    private final StoragePathResolver storagePathResolver;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path dir = storagePathResolver.getImageStoreDir();
        String location = dir.toUri().toString();
        if (!location.endsWith("/")) {
            location = location + "/";
        }
        String pattern = properties.getCrawl().getImageUrlPrefix() + "/**";
        registry.addResourceHandler(pattern)
                .addResourceLocations(location)
                .setCachePeriod(7 * 24 * 3600);
    }
}
