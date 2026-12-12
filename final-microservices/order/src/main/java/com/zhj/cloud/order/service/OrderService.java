package com.zhj.cloud.order.service;

import com.zhj.cloud.common.result.PageResult;
import com.zhj.cloud.order.dto.OrderQuery;
import com.zhj.cloud.order.dto.OrderResponse;

/**
 * @brief 订单服务
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public interface OrderService {

    /**
     * @brief 直接购买（锁定商品 + 生成待支付订单）
     * @param productId 商品 id
     * @return 订单
     */
    OrderResponse create(Long productId);

    /**
     * @brief 支付（扣款 + 卖家入账 + 商品售出）
     * @param orderId 订单 id
     */
    void pay(Long orderId);

    /**
     * @brief 卖家发货
     * @param orderId 订单 id
     */
    void ship(Long orderId);

    /**
     * @brief 买家确认收货
     * @param orderId 订单 id
     */
    void confirm(Long orderId);

    /**
     * @brief 取消订单（仅待支付）
     * @param orderId 订单 id
     */
    void cancel(Long orderId);

    /**
     * @brief 超时取消（系统调用，幂等）
     * @param orderId 订单 id
     */
    void cancelByTimeout(Long orderId);

    /**
     * @brief 我的订单
     * @param query 查询条件
     * @return 分页结果
     */
    PageResult<OrderResponse> page(OrderQuery query);

    /**
     * @brief 订单详情
     * @param orderId 订单 id
     * @return 订单
     */
    OrderResponse detail(Long orderId);
}
