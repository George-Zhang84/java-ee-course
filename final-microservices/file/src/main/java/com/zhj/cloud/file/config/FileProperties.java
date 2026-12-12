package com.zhj.cloud.file.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @brief 文件服务配置
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@ConfigurationProperties(prefix = "file")
public class FileProperties {

    /** @brief 存储根目录 */
    private String uploadDir = "./uploads";

    /** @brief 对外 URL 前缀 */
    private String urlPrefix = "/uploads";

    /** @brief 单文件大小上限（MB） */
    private int maxSizeMb = 5;
}
