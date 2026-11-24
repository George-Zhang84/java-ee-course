package com.zhj.newshub.controller;

import com.zhj.newshub.common.PageResult;
import com.zhj.newshub.common.Result;
import com.zhj.newshub.dto.response.NewsListVO;
import com.zhj.newshub.security.SecurityUtils;
import com.zhj.newshub.service.FavoriteService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/favorites")
@RequiredArgsConstructor
public class FavoriteController {

    private final FavoriteService favoriteService;

    @GetMapping
    public Result<PageResult<NewsListVO>> page(@RequestParam(defaultValue = "1") @Min(1) long page,
                                                @RequestParam(defaultValue = "10") @Min(1) @Max(50) long size) {
        Long userId = SecurityUtils.requireUser().getId();
        return Result.ok(favoriteService.page(page, size, userId));
    }

    @PostMapping("/{newsId}")
    public Result<Void> add(@PathVariable Long newsId) {
        favoriteService.add(newsId, SecurityUtils.requireUser().getId());
        return Result.ok();
    }

    @DeleteMapping("/{newsId}")
    public Result<Void> remove(@PathVariable Long newsId) {
        favoriteService.remove(newsId, SecurityUtils.requireUser().getId());
        return Result.ok();
    }
}
