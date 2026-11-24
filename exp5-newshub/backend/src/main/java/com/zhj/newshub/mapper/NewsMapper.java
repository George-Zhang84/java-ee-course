package com.zhj.newshub.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhj.newshub.dto.request.NewsQuery;
import com.zhj.newshub.dto.response.CategoryStatVO;
import com.zhj.newshub.dto.response.NewsDetailVO;
import com.zhj.newshub.dto.response.NewsListVO;
import com.zhj.newshub.dto.response.SourceStatVO;
import com.zhj.newshub.dto.response.TrendPointVO;
import com.zhj.newshub.entity.News;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;

public interface NewsMapper extends BaseMapper<News> {

    IPage<NewsListVO> selectNewsPage(Page<NewsListVO> page, @Param("q") NewsQuery q);

    NewsDetailVO selectNewsDetail(@Param("id") Long id);

    List<NewsListVO> selectHot(@Param("limit") int limit);

    List<NewsListVO> selectRelated(@Param("id") Long id, @Param("categoryId") Long categoryId, @Param("limit") int limit);

    IPage<NewsListVO> selectFavoritePage(Page<NewsListVO> page, @Param("userId") Long userId);

    /**
     * 幂等写入：唯一键冲突时更新内容，但不覆盖浏览数/收藏数。
     *
     * @return 1 新增，2 更新，0 无变化
     */
    int insertOnDuplicate(@Param("n") News news);

    int incrementViewCount(@Param("id") Long id);

    int changeFavoriteCount(@Param("id") Long id, @Param("delta") int delta);

    List<String> selectExistingUrlMd5(@Param("md5List") Collection<String> md5List);

    Long selectIdByUrlMd5(@Param("urlMd5") String urlMd5);

    List<CategoryStatVO> countByCategory();

    List<SourceStatVO> countBySource();

    List<TrendPointVO> countTrend(@Param("days") int days);

    long sumViews();
}
