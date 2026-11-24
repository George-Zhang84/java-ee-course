package com.zhj.newshub.controller;

import com.zhj.newshub.common.Result;
import com.zhj.newshub.dto.response.CrawlStatusVO;
import com.zhj.newshub.service.StatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
public class StatsController {

    private final StatsService statsService;

    @GetMapping("/crawl")
    public Result<CrawlStatusVO> crawlStatus() {
        return Result.ok(statsService.crawlStatus());
    }
}
