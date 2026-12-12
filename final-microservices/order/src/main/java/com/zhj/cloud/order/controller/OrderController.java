package com.zhj.cloud.order.controller;

import com.zhj.cloud.common.annotation.RequirePermission;
import com.zhj.cloud.common.result.PageResult;
import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.order.dto.OrderCreateRequest;
import com.zhj.cloud.order.dto.OrderQuery;
import com.zhj.cloud.order.dto.OrderResponse;
import com.zhj.cloud.order.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * @brief 订单接口
 *
 * 两层校验：{@code @RequirePermission} 判断"有没有这个功能"，
 * Service 内判断"是不是这单的参与方"。缺任何一个都会留下越权口子。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    /**
     * @brief 直接购买
     * @param request 下单请求
     * @return 订单
     */
    @PostMapping
    public Result<OrderResponse> create(@Valid @RequestBody OrderCreateRequest request) {
        return Result.ok("下单成功，请尽快支付", orderService.create(request.getProductId()));
    }

    /**
     * @brief 我的订单
     * @param query 查询条件
     * @return 分页结果
     */
    @GetMapping
    public Result<PageResult<OrderResponse>> list(OrderQuery query) {
        return Result.ok(orderService.page(query));
    }

    /**
     * @brief 订单详情
     * @param id 订单 id
     * @return 订单
     */
    @GetMapping("/{id}")
    public Result<OrderResponse> detail(@PathVariable Long id) {
        return Result.ok(orderService.detail(id));
    }

    /**
     * @brief 支付
     * @param id 订单 id
     * @return 空响应
     */
    @RequirePermission("order:pay")
    @PostMapping("/{id}/pay")
    public Result<Void> pay(@PathVariable Long id) {
        orderService.pay(id);
        return Result.ok("支付成功", null);
    }

    /**
     * @brief 卖家发货
     * @param id 订单 id
     * @return 空响应
     */
    @RequirePermission("order:ship")
    @PostMapping("/{id}/ship")
    public Result<Void> ship(@PathVariable Long id) {
        orderService.ship(id);
        return Result.ok("发货成功", null);
    }

    /**
     * @brief 买家确认收货
     * @param id 订单 id
     * @return 空响应
     */
    @RequirePermission("order:confirm")
    @PostMapping("/{id}/confirm")
    public Result<Void> confirm(@PathVariable Long id) {
        orderService.confirm(id);
        return Result.ok("确认收货成功，交易完成", null);
    }

    /**
     * @brief 取消订单（仅待支付）
     * @param id 订单 id
     * @return 空响应
     */
    @RequirePermission("order:cancel")
    @PostMapping("/{id}/cancel")
    public Result<Void> cancel(@PathVariable Long id) {
        orderService.cancel(id);
        return Result.ok("订单已取消", null);
    }
}
