package com.zhj.newshub.config;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 统一解析运行期目录。
 *
 * <p>项目里配置的是相对路径（如 {@code ./data/news-images}），而相对路径
 * 会随 Java 进程的工作目录变化：
 * <ul>
 *   <li>命令行在 {@code backend} 目录启动：{@code backend/data/...}；</li>
 *   <li>IntelliJ 以项目根目录启动：默认会去找 {@code exp5-newshub/data/...}，
 *       但历史文件实际在 {@code exp5-newshub/backend/data/...}。</li>
 * </ul>
 * 这个类把“配置路径”解析成唯一绝对目录，静态资源映射和图片下载共用，
 * 避免“文件存在但 /uploads 返回 404”的环境差异。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StoragePathResolver {

    private final NewsHubProperties properties;
    private Path imageDir;
    private Path failedHtmlDir;

    @PostConstruct
    public void init() throws IOException {
        this.imageDir = resolveDirectory(properties.getCrawl().getImageStoreDir());
        this.failedHtmlDir = resolveDirectory(properties.getCrawl().getFailedHtmlDir());
        Files.createDirectories(imageDir);
        Files.createDirectories(failedHtmlDir);
        log.info("图片存储目录: {}", imageDir);
        log.info("失败快照目录: {}", failedHtmlDir);
    }

    public Path getImageStoreDir() {
        return imageDir == null ? resolveDirectory(properties.getCrawl().getImageStoreDir()) : imageDir;
    }

    public Path getFailedHtmlDir() {
        return failedHtmlDir == null ? resolveDirectory(properties.getCrawl().getFailedHtmlDir()) : failedHtmlDir;
    }

    private Path resolveDirectory(String configured) {
        Path raw = Paths.get(configured);
        if (raw.isAbsolute()) {
            return raw.normalize();
        }
        Path cwd = Paths.get(System.getProperty("user.dir")).toAbsolutePath().normalize();
        Path primary = cwd.resolve(raw).normalize();
        // 从工程根启动时，backend/pom.xml 是比“根目录下恰好存在 data”更可靠的判据；
        // 避免旧版本在根目录留下的空 data 目录覆盖 backend/data 的历史图片。
        Path backendModule = cwd.resolve("backend");
        if (Files.isRegularFile(backendModule.resolve("pom.xml"))) {
            return backendModule.resolve(raw).normalize();
        }
        if (Files.isDirectory(primary)) {
            return primary;
        }
        // IDE 常以项目根为工作目录，而数据目录在 backend 下
        Path underBackend = backendModule.resolve(raw).normalize();
        if (Files.isDirectory(underBackend)) {
            return underBackend;
        }
        // 全新环境：如果当前目录下存在 backend，就把运行期数据放在 backend 下，
        // 与 mvn spring-boot:run 的默认工作目录保持一致
        if (Files.isDirectory(backendModule)) {
            return underBackend;
        }
        return primary;
    }
}
