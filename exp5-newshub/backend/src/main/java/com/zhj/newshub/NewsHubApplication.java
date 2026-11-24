package com.zhj.newshub;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * NewsHub 应用入口。
 *
 * <p>实验五：基于网络爬虫的新闻网站。技术栈 Spring Boot 3 + Jsoup +
 * java.net.http.HttpClient + MyBatis-Plus + MySQL + Vue 3。
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@MapperScan("com.zhj.newshub.mapper")
@EnableScheduling
public class NewsHubApplication {

    public static void main(String[] args) {
        SpringApplication.run(NewsHubApplication.class, args);
    }
}
