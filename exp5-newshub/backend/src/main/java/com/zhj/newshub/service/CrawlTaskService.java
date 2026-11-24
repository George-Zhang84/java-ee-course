package com.zhj.newshub.service;

import com.zhj.newshub.common.PageResult;
import com.zhj.newshub.dto.request.ItemQuery;
import com.zhj.newshub.dto.request.LogQuery;
import com.zhj.newshub.dto.request.TaskQuery;
import com.zhj.newshub.dto.request.TaskStartRequest;
import com.zhj.newshub.entity.CrawlItem;
import com.zhj.newshub.entity.CrawlLog;
import com.zhj.newshub.entity.CrawlTask;
import com.zhj.newshub.security.LoginUser;

public interface CrawlTaskService {

    CrawlTask start(TaskStartRequest request, LoginUser operator);

    CrawlTask startScheduled(Long sourceId, int maxPages, String operatorName);

    CrawlTask resume(Long taskId, LoginUser operator);

    void cancel(Long taskId, LoginUser operator);

    CrawlTask get(Long taskId);

    PageResult<CrawlTask> page(TaskQuery query);

    PageResult<CrawlItem> items(Long taskId, ItemQuery query);

    PageResult<CrawlLog> logs(Long taskId, LogQuery query);
}
