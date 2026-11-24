package com.zhj.newshub.service;

import com.zhj.newshub.dto.response.CrawlStatusVO;
import com.zhj.newshub.dto.response.DashboardVO;

public interface StatsService {

    CrawlStatusVO crawlStatus();

    DashboardVO dashboard();
}
