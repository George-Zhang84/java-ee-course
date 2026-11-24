package com.zhj.newshub.crawler;

import com.zhj.newshub.config.NewsHubProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 解析失败时保存原始 HTML 快照，便于站点改版后回溯选择器。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HtmlSnapshotService {

    private static final int MAX_SNAPSHOT_BYTES = 4 * 1024 * 1024;

    private final NewsHubProperties properties;

    public String save(Long taskId, String urlMd5, String html) {
        if (html == null || html.isEmpty() || html.length() > MAX_SNAPSHOT_BYTES) {
            return null;
        }
        try {
            Path dir = Paths.get(properties.getCrawl().getFailedHtmlDir())
                    .toAbsolutePath().normalize().resolve(String.valueOf(taskId));
            Files.createDirectories(dir);
            Path file = dir.resolve(urlMd5 + ".html");
            Files.writeString(file, html, StandardCharsets.UTF_8);
            return file.toString();
        } catch (Exception e) {
            log.warn("保存 HTML 快照失败 taskId={} md5={} msg={}", taskId, urlMd5, e.getMessage());
            return null;
        }
    }
}
