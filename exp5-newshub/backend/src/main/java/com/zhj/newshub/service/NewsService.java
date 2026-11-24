package com.zhj.newshub.service;

import com.zhj.newshub.common.PageResult;
import com.zhj.newshub.dto.request.NewsQuery;
import com.zhj.newshub.dto.response.NewsDetailVO;
import com.zhj.newshub.dto.response.NewsListVO;

import java.util.List;

public interface NewsService {

    PageResult<NewsListVO> page(NewsQuery query, Long userId);

    NewsDetailVO detail(Long id, Long userId, String clientIp);

    List<NewsListVO> hot(int limit);

    List<NewsListVO> related(Long id, Long categoryId, int limit);

    PageResult<NewsListVO> favorites(long page, long size, Long userId);
}
