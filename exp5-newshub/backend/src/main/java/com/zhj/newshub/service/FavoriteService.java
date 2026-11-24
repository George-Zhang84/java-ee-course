package com.zhj.newshub.service;

import com.zhj.newshub.common.PageResult;
import com.zhj.newshub.dto.response.NewsListVO;

public interface FavoriteService {

    void add(Long newsId, Long userId);

    void remove(Long newsId, Long userId);

    PageResult<NewsListVO> page(long page, long size, Long userId);
}
