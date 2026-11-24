package com.zhj.newshub.crawler.store;

import com.zhj.newshub.common.BizException;
import com.zhj.newshub.common.ResultCode;
import com.zhj.newshub.crawler.image.ImageLocalizer;
import com.zhj.newshub.crawler.image.LocalizedResult;
import com.zhj.newshub.entity.News;
import com.zhj.newshub.mapper.NewsMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 单条新闻入库：新闻 + 图片记录在同一个事务里。
 *
 * <p>使用 INSERT ... ON DUPLICATE KEY UPDATE 保证幂等：
 * 多线程/重复任务同时写入同一条新闻也不会产生重复行。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NewsStoreService {

    private final NewsMapper newsMapper;
    private final ImageLocalizer imageLocalizer;

    @Transactional(rollbackFor = Exception.class)
    public StoreResult store(News news, LocalizedResult localized) {
        LocalDateTime now = LocalDateTime.now();
        news.setContentHtml(localized.getContentHtml());
        if (localized.getCoverImage() != null) {
            news.setCoverImage(localized.getCoverImage());
        }
        news.setStatus(1);
        news.setCrawlTime(now);
        news.setCreatedAt(now);
        news.setUpdatedAt(now);

        int rows = newsMapper.insertOnDuplicate(news);
        Long newsId = newsMapper.selectIdByUrlMd5(news.getUrlMd5());
        if (newsId == null) {
            throw new BizException(ResultCode.SYSTEM_ERROR, "新闻入库后未能获取主键: " + news.getUrlMd5());
        }
        imageLocalizer.persistRecords(newsId, localized.getImages());
        log.debug("新闻入库 newsId={} rows={} title={}", newsId, rows, news.getTitle());
        return new StoreResult(newsId, rows);
    }
}
