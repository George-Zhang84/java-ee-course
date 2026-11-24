package com.zhj.newshub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhj.newshub.common.PageResult;
import com.zhj.newshub.dto.response.NewsListVO;
import com.zhj.newshub.entity.Favorite;
import com.zhj.newshub.entity.News;
import com.zhj.newshub.mapper.FavoriteMapper;
import com.zhj.newshub.mapper.NewsMapper;
import com.zhj.newshub.service.FavoriteService;
import com.zhj.newshub.service.NewsService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 收藏服务。
 *
 * <p>并发安全：先 INSERT（唯一索引兜底），影响行数为 1 才把 news.favorite_count +1；
 * 删除同理。这样重复点击不会把计数刷爆，也不需要“先查再改”。
 */
@Service
@RequiredArgsConstructor
public class FavoriteServiceImpl implements FavoriteService {

    private final FavoriteMapper favoriteMapper;
    private final NewsMapper newsMapper;
    private final NewsService newsService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void add(Long newsId, Long userId) {
        News news = newsMapper.selectById(newsId);
        if (news == null || news.getStatus() == null || news.getStatus() != 1) {
            throw new com.zhj.newshub.common.BizException(
                    com.zhj.newshub.common.ResultCode.NOT_FOUND, "新闻不存在或已下线");
        }
        Favorite favorite = new Favorite();
        favorite.setUserId(userId);
        favorite.setNewsId(newsId);
        favorite.setCreatedAt(LocalDateTime.now());
        try {
            favoriteMapper.insert(favorite);
            newsMapper.changeFavoriteCount(newsId, 1);
        } catch (DuplicateKeyException ignored) {
            // 已经收藏过，幂等返回
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long newsId, Long userId) {
        int rows = favoriteMapper.delete(new LambdaQueryWrapper<Favorite>()
                .eq(Favorite::getUserId, userId)
                .eq(Favorite::getNewsId, newsId));
        if (rows > 0) {
            newsMapper.changeFavoriteCount(newsId, -1);
        }
    }

    @Override
    public PageResult<NewsListVO> page(long page, long size, Long userId) {
        return newsService.favorites(page, size, userId);
    }
}
