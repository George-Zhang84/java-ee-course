package com.zhj.cloud.order.controller;

import com.zhj.cloud.common.annotation.RequirePermission;
import com.zhj.cloud.common.result.PageResult;
import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.order.dto.OfferCreateRequest;
import com.zhj.cloud.order.dto.OfferCreateResponse;
import com.zhj.cloud.order.dto.OfferResponse;
import com.zhj.cloud.order.service.BargainService;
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
 * @brief 议价接口
 *
 * <p>接受报价会直接生成订单，因此返回订单 id，前端可跳转到"待支付"。
 * 权限码与实验四一致（{@code bargain:offer} / {@code bargain:handle}），
 * 前端菜单与按钮的显隐逻辑不需要改。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@RestController
@RequestMapping("/api/offers")
@RequiredArgsConstructor
public class OfferController {

    private final BargainService bargainService;

    /**
     * @brief 买家出价（达到卖家底价时自动成交）
     * @param request 出价请求
     * @return 出价结果
     */
    @RequirePermission("bargain:offer")
    @PostMapping
    public Result<OfferCreateResponse> create(@Valid @RequestBody OfferCreateRequest request) {
        OfferCreateResponse response = bargainService.createOffer(request);
        return Result.ok(response.getMessage(), response);
    }

    /**
     * @brief 我发出的报价
     * @param page 页码
     * @param size 每页条数
     * @return 分页结果
     */
    @GetMapping("/sent")
    public Result<PageResult<OfferResponse>> sent(@RequestParam(defaultValue = "1") int page,
                                                  @RequestParam(defaultValue = "10") int size) {
        return Result.ok(bargainService.pageSent(page, size));
    }

    /**
     * @brief 我收到的报价
     * @param page 页码
     * @param size 每页条数
     * @return 分页结果
     */
    @GetMapping("/received")
    public Result<PageResult<OfferResponse>> received(@RequestParam(defaultValue = "1") int page,
                                                      @RequestParam(defaultValue = "10") int size) {
        return Result.ok(bargainService.pageReceived(page, size));
    }

    /**
     * @brief 卖家接受报价（锁商品并生成订单）
     * @param id 报价单 id
     * @return 订单 id
     */
    @RequirePermission("bargain:handle")
    @PostMapping("/{id}/accept")
    public Result<Long> accept(@PathVariable Long id) {
        return Result.ok("已接受报价，等待买家支付", bargainService.accept(id));
    }

    /**
     * @brief 卖家拒绝报价
     * @param id 报价单 id
     * @return 空响应
     */
    @RequirePermission("bargain:handle")
    @PostMapping("/{id}/reject")
    public Result<Void> reject(@PathVariable Long id) {
        bargainService.reject(id);
        return Result.ok("已拒绝该报价", null);
    }

    /**
     * @brief 买家撤回报价
     * @param id 报价单 id
     * @return 空响应
     */
    @PostMapping("/{id}/cancel")
    public Result<Void> cancel(@PathVariable Long id) {
        bargainService.cancel(id);
        return Result.ok("已撤回报价", null);
    }
}
