package com.zhj.newshub.crawler;

import com.zhj.newshub.entity.CrawlLog;
import com.zhj.newshub.mapper.CrawlLogMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 抓取日志：既写数据库供后台展示，也写应用日志（带 taskId）。
 * 写库失败不能影响抓取主流程，因此全部吞掉异常。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrawlLogService {

    private final CrawlLogMapper crawlLogMapper;

    public void info(Long taskId, Long itemId, String stage, String message, String url,
                     Integer httpStatus, Long durationMs) {
        write(taskId, itemId, CrawlStatus.LEVEL_INFO, stage, message, url, httpStatus, durationMs);
    }

    public void warn(Long taskId, Long itemId, String stage, String message, String url,
                     Integer httpStatus, Long durationMs) {
        write(taskId, itemId, CrawlStatus.LEVEL_WARN, stage, message, url, httpStatus, durationMs);
    }

    public void error(Long taskId, Long itemId, String stage, String message, String url,
                      Integer httpStatus, Long durationMs) {
        write(taskId, itemId, CrawlStatus.LEVEL_ERROR, stage, message, url, httpStatus, durationMs);
    }

    private void write(Long taskId, Long itemId, String level, String stage, String message,
                       String url, Integer httpStatus, Long durationMs) {
        if (taskId == null) {
            return;
        }
        String safeMessage = message == null ? "" : (message.length() > 1900 ? message.substring(0, 1900) : message);
        try {
            CrawlLog entity = new CrawlLog();
            entity.setTaskId(taskId);
            entity.setItemId(itemId);
            entity.setLevel(level);
            entity.setStage(stage);
            entity.setMessage(safeMessage);
            entity.setUrl(url);
            entity.setHttpStatus(httpStatus);
            entity.setDurationMs(durationMs);
            entity.setCreatedAt(LocalDateTime.now());
            crawlLogMapper.insert(entity);
        } catch (Exception e) {
            log.warn("抓取日志写库失败 taskId={} msg={}", taskId, e.getMessage());
        }
        if (CrawlStatus.LEVEL_ERROR.equals(level)) {
            log.error("[task:{}][{}] {} url={}", taskId, stage, safeMessage, url);
        } else if (CrawlStatus.LEVEL_WARN.equals(level)) {
            log.warn("[task:{}][{}] {} url={}", taskId, stage, safeMessage, url);
        } else {
            log.info("[task:{}][{}] {} url={}", taskId, stage, safeMessage, url);
        }
    }
}
