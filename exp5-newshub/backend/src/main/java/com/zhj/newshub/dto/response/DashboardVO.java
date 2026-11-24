package com.zhj.newshub.dto.response;

import com.zhj.newshub.entity.CrawlTask;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 管理端仪表盘。
 */
@Data
public class DashboardVO {

    private long newsTotal;
    private long todayNew;
    private long favoriteTotal;
    private long userTotal;
    private long sourceCount;
    private long imageCount;
    private long totalViews;
    private int runningTaskCount;
    private List<CategoryStatVO> categoryStats = new ArrayList<>();
    private List<SourceStatVO> sourceStats = new ArrayList<>();
    private List<TrendPointVO> trend = new ArrayList<>();
    private List<CrawlTask> recentTasks = new ArrayList<>();
}
