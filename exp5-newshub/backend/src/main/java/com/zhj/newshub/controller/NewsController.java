package com.zhj.newshub.controller;

import com.zhj.newshub.common.PageResult;
import com.zhj.newshub.common.Result;
import com.zhj.newshub.dto.request.NewsQuery;
import com.zhj.newshub.dto.response.NewsDetailVO;
import com.zhj.newshub.dto.response.NewsListVO;
import com.zhj.newshub.security.SecurityUtils;
import com.zhj.newshub.service.NewsService;
import com.zhj.newshub.util.IpUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/news")
@RequiredArgsConstructor
public class NewsController {

    private final NewsService newsService;

    @GetMapping
    public Result<PageResult<NewsListVO>> page(@Valid @ModelAttribute NewsQuery query) {
        return Result.ok(newsService.page(query, SecurityUtils.currentUserIdOrNull()));
    }

    @GetMapping("/hot")
    public Result<List<NewsListVO>> hot(@RequestParam(defaultValue = "10")
                                        @Min(1) @Max(50) int limit) {
        return Result.ok(newsService.hot(limit));
    }

    @GetMapping("/{id:[0-9]+}")
    public Result<NewsDetailVO> detail(@PathVariable Long id, HttpServletRequest request) {
        return Result.ok(newsService.detail(id, SecurityUtils.currentUserIdOrNull(), IpUtil.clientIp(request)));
    }

    @GetMapping("/{id:[0-9]+}/related")
    public Result<List<NewsListVO>> related(@PathVariable Long id,
                                            @RequestParam Long categoryId,
                                            @RequestParam(defaultValue = "6") @Min(1) @Max(12) int limit) {
        return Result.ok(newsService.related(id, categoryId, limit));
    }
}
