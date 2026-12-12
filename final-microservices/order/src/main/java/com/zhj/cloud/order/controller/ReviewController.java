package com.zhj.cloud.order.controller;

import com.zhj.cloud.common.annotation.RequirePermission;
import com.zhj.cloud.common.result.PageResult;
import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.order.dto.ReviewCreateRequest;
import com.zhj.cloud.order.dto.ReviewResponse;
import com.zhj.cloud.order.service.ReviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * @brief 评价接口
 *
 * <p>商品评价查询挂在 {@code /api/products/{id}/reviews} 下（语义上属于商品资源），
 * 网关为这条路径单独配了一条路由指向 order 服务，并且允许游客访问；
 * 其余接口都要求登录。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    /**
     * @brief 发表评价（订单完成后，买卖双方各一次）
     * @param request 评价请求
     * @return 空响应
     */
    @RequirePermission("review:create")
    @PostMapping("/reviews")
    public Result<Void> create(@Valid @RequestBody ReviewCreateRequest request) {
        reviewService.create(request);
        return Result.ok("评价成功，感谢反馈", null);
    }

    /**
     * @brief 商品评价列表（游客可访问）
     * @param productId 商品 id
     * @param page 页码
     * @param size 每页条数
     * @return 分页结果
     */
    @GetMapping("/products/{productId}/reviews")
    public Result<PageResult<ReviewResponse>> byProduct(@PathVariable Long productId,
                                                        @RequestParam(defaultValue = "1") int page,
                                                        @RequestParam(defaultValue = "10") int size) {
        return Result.ok(reviewService.pageByProduct(productId, page, size));
    }

    /**
     * @brief 我发出的评价
     * @param page 页码
     * @param size 每页条数
     * @return 分页结果
     */
    @GetMapping("/reviews/mine")
    public Result<PageResult<ReviewResponse>> mine(@RequestParam(defaultValue = "1") int page,
                                                   @RequestParam(defaultValue = "10") int size) {
        return Result.ok(reviewService.pageMine(page, size));
    }

    /**
     * @brief 我收到的评价
     * @param page 页码
     * @param size 每页条数
     * @return 分页结果
     */
    @GetMapping("/reviews/received")
    public Result<PageResult<ReviewResponse>> received(@RequestParam(defaultValue = "1") int page,
                                                       @RequestParam(defaultValue = "10") int size) {
        return Result.ok(reviewService.pageReceived(page, size));
    }
}
