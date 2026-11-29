package com.zhj.newshub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhj.newshub.config.NewsHubProperties;
import com.zhj.newshub.crawler.CrawlTaskManager;
import com.zhj.newshub.dto.response.CrawlStatusVO;
import com.zhj.newshub.dto.response.DashboardVO;
import com.zhj.newshub.dto.response.TrendPointVO;
import com.zhj.newshub.entity.CrawlTask;
import com.zhj.newshub.entity.News;
import com.zhj.newshub.entity.NewsSource;
import com.zhj.newshub.entity.SysUser;
import com.zhj.newshub.mapper.CrawlTaskMapper;
import com.zhj.newshub.mapper.FavoriteMapper;
import com.zhj.newshub.mapper.NewsImageMapper;
import com.zhj.newshub.mapper.NewsMapper;
import com.zhj.newshub.mapper.NewsSourceMapper;
import com.zhj.newshub.mapper.SysUserMapper;
import com.zhj.newshub.service.StatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StatsServiceImpl implements StatsService {

    private final NewsMapper newsMapper;
    private final NewsSourceMapper sourceMapper;
    private final NewsImageMapper imageMapper;
    private final FavoriteMapper favoriteMapper;
    private final SysUserMapper userMapper;
    private final CrawlTaskMapper taskMapper;
    private final CrawlTaskManager taskManager;
    private final NewsHubProperties properties;

    @Override
    public CrawlStatusVO crawlStatus() {
        CrawlStatusVO vo = new CrawlStatusVO();
        vo.setNewsTotal(countNews());
        vo.setSourceCount(count(sourceMapper.selectCount(new LambdaQueryWrapper<NewsSource>()
                .eq(NewsSource::getEnabled, 1))));
        vo.setImageCount(count(imageMapper.selectCount(null)));
        vo.setTodayNew(count(newsMapper.selectCount(new LambdaQueryWrapper<News>()
                .eq(News::getStatus, 1)
                .ge(News::getCreatedAt, LocalDate.now().atStartOfDay()))));
        vo.setTotalViews(newsMapper.sumViews());
        vo.setRunningTaskCount(taskManager.runningCount());
        vo.setPageQps(properties.getCrawl().getPageQps());
        vo.setAssetQps(properties.getCrawl().getAssetQps());
        vo.setIncrementalThreshold(properties.getCrawl().getIncrementalExistingThreshold());
        vo.setMaxImagesPerArticle(properties.getCrawl().getMaxImagesPerArticle());

        CrawlTask latestSuccess = taskMapper.selectLatestSuccess();
        if (latestSuccess != null) {
            vo.setLastSuccessTime(latestSuccess.getEndTime());
        }
        List<CrawlTask> recent = taskMapper.selectList(new LambdaQueryWrapper<CrawlTask>()
                .orderByDesc(CrawlTask::getId)
                .last("LIMIT 8"));
        vo.setRecentTasks(recent.stream().map(this::toRecent).toList());
        if (!recent.isEmpty()) {
            vo.setLastTaskNo(recent.get(0).getTaskNo());
            vo.setLastTaskStatus(recent.get(0).getStatus());
        }
        return vo;
    }

    @Override
    public DashboardVO dashboard() {
        DashboardVO vo = new DashboardVO();
        vo.setNewsTotal(countNews());
        vo.setTodayNew(count(newsMapper.selectCount(new LambdaQueryWrapper<News>()
                .eq(News::getStatus, 1)
                .ge(News::getCreatedAt, LocalDate.now().atStartOfDay()))));
        vo.setFavoriteTotal(count(favoriteMapper.selectCount(null)));
        vo.setUserTotal(count(userMapper.selectCount(null)));
        vo.setSourceCount(count(sourceMapper.selectCount(new LambdaQueryWrapper<NewsSource>()
                .eq(NewsSource::getEnabled, 1))));
        vo.setImageCount(count(imageMapper.selectCount(null)));
        vo.setTotalViews(newsMapper.sumViews());
        vo.setRunningTaskCount(taskManager.runningCount());
        vo.setCategoryStats(newsMapper.countByCategory());
        vo.setSourceStats(newsMapper.countBySource());
        vo.setTrend(buildTrend(7));
        vo.setRecentTasks(taskMapper.selectList(new LambdaQueryWrapper<CrawlTask>()
                .orderByDesc(CrawlTask::getId)
                .last("LIMIT 10")));
        return vo;
    }

    private List<TrendPointVO> buildTrend(int days) {
        Map<String, Long> counts = newsMapper.countTrend(days).stream()
                .collect(Collectors.toMap(TrendPointVO::getDate, TrendPointVO::getCount));
        List<TrendPointVO> points = new ArrayList<>(days);
        for (int i = days - 1; i >= 0; i--) {
            String date = LocalDate.now().minusDays(i).toString();
            TrendPointVO point = new TrendPointVO();
            point.setDate(date);
            point.setCount(counts.getOrDefault(date, 0L));
            points.add(point);
        }
        return points;
    }

    private CrawlStatusVO.RecentTask toRecent(CrawlTask task) {
        CrawlStatusVO.RecentTask recent = new CrawlStatusVO.RecentTask();
        recent.setId(task.getId());
        recent.setTaskNo(task.getTaskNo());
        recent.setSourceName(task.getSourceName());
        recent.setMode(task.getMode());
        recent.setStatus(task.getStatus());
        recent.setInsertedCount(task.getInsertedCount());
        recent.setUpdatedCount(task.getUpdatedCount());
        recent.setFailedCount(task.getFailedCount());
        recent.setStartTime(task.getStartTime());
        recent.setEndTime(task.getEndTime());
        recent.setDurationMs(task.getDurationMs());
        return recent;
    }

    private long countNews() {
        return count(newsMapper.selectCount(new LambdaQueryWrapper<News>().eq(News::getStatus, 1)));
    }

    private long count(Long value) {
        return value == null ? 0 : value;
    }
}
