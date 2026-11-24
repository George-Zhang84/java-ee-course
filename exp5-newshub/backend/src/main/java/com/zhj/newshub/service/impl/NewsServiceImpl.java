package com.zhj.newshub.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.zhj.newshub.common.BizException;
import com.zhj.newshub.common.PageResult;
import com.zhj.newshub.common.ResultCode;
import com.zhj.newshub.config.NewsHubProperties;
import com.zhj.newshub.dto.request.NewsQuery;
import com.zhj.newshub.dto.response.NewsDetailVO;
import com.zhj.newshub.dto.response.NewsListVO;
import com.zhj.newshub.mapper.FavoriteMapper;
import com.zhj.newshub.mapper.NewsMapper;
import com.zhj.newshub.service.NewsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 新闻查询服务。
 *
 * <p>列表不查正文大字段；热榜加 60 秒本地缓存；浏览量在 10 分钟内
 * 按“用户/IP + 新闻”去重，避免刷新一次涨一次。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NewsServiceImpl implements NewsService {

    private final NewsMapper newsMapper;
    private final FavoriteMapper favoriteMapper;
    private final NewsHubProperties properties;

    private final Cache<String, Boolean> viewDedup = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofMinutes(10))
            .maximumSize(200_000)
            .build();

    private volatile Cache<Integer, List<NewsListVO>> hotCache;

    @Override
    public PageResult<NewsListVO> page(NewsQuery query, Long userId) {
        normalize(query);
        Page<NewsListVO> page = new Page<>(query.getPage(), query.getSize());
        var result = newsMapper.selectNewsPage(page, query);
        decorateFavorites(result.getRecords(), userId);
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), result.getRecords());
    }

    @Override
    public NewsDetailVO detail(Long id, Long userId, String clientIp) {
        NewsDetailVO detail = newsMapper.selectNewsDetail(id);
        if (detail == null) {
            throw new BizException(ResultCode.NOT_FOUND, "新闻不存在或已下线");
        }
        boolean favorited = userId != null && !favoriteMapper.selectFavoritedNewsIds(userId, List.of(id)).isEmpty();
        detail.setFavorited(favorited);

        String viewKey = (userId != null ? "u:" + userId : "ip:" + clientIp) + ":" + id;
        boolean firstView = viewDedup.asMap().putIfAbsent(viewKey, Boolean.TRUE) == null;
        if (firstView) {
            newsMapper.incrementViewCount(id);
            detail.setViewCount((detail.getViewCount() == null ? 0 : detail.getViewCount()) + 1);
        }
        return detail;
    }

    @Override
    public List<NewsListVO> hot(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 50));
        return hotCache(safeLimit);
    }

    private List<NewsListVO> hotCache(int limit) {
        Cache<Integer, List<NewsListVO>> cache = hotCache;
        if (cache == null) {
            synchronized (this) {
                if (hotCache == null) {
                    hotCache = Caffeine.newBuilder()
                            .expireAfterWrite(Duration.ofSeconds(Math.max(10, properties.getHotCacheSeconds())))
                            .maximumSize(20)
                            .build();
                }
                cache = hotCache;
            }
        }
        return cache.get(limit, newsMapper::selectHot);
    }

    @Override
    public List<NewsListVO> related(Long id, Long categoryId, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 12));
        return newsMapper.selectRelated(id, categoryId, safeLimit);
    }

    @Override
    public PageResult<NewsListVO> favorites(long pageNo, long size, Long userId) {
        if (userId == null) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        long safeSize = Math.max(1, Math.min(size, 50));
        Page<NewsListVO> page = new Page<>(Math.max(1, pageNo), safeSize);
        var result = newsMapper.selectFavoritePage(page, userId);
        result.getRecords().forEach(item -> item.setFavorited(true));
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), result.getRecords());
    }

    private void decorateFavorites(List<NewsListVO> records, Long userId) {
        if (records == null || records.isEmpty()) {
            return;
        }
        if (userId == null) {
            records.forEach(item -> item.setFavorited(false));
            return;
        }
        List<Long> ids = records.stream().map(NewsListVO::getId).toList();
        Set<Long> favorited = new HashSet<>(favoriteMapper.selectFavoritedNewsIds(userId, ids));
        records.forEach(item -> item.setFavorited(favorited.contains(item.getId())));
    }

    private void normalize(NewsQuery query) {
        String keyword = query.getKeyword();
        if (keyword != null) {
            keyword = keyword.trim();
            if (keyword.length() > 50) {
                keyword = keyword.substring(0, 50);
            }
            query.setKeyword(keyword.isEmpty() ? null : keyword);
        }
        if (query.getSort() == null || query.getSort().isBlank()) {
            query.setSort("latest");
        }
        query.setPage(Math.max(1, query.getPage()));
        query.setSize(Math.max(1, Math.min(query.getSize(), 50)));
    }
}
