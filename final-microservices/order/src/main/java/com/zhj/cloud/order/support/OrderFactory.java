package com.zhj.cloud.order.support;

import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.order.client.UserClient;
import com.zhj.cloud.order.dto.ProductSnapshot;
import com.zhj.cloud.order.entity.Order;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

/**
 * @brief 订单工厂（工厂模式）
 *
 * <p>系统里有两条下单入口：<b>直接购买</b>（金额取挂牌价）与<b>议价成交</b>（金额取报价）。
 * 两者的差异只有「金额、来源、报价单 id」三个字段，其余（单号、快照、初始状态、创建时间）
 * 完全一致。如果各写一份，最容易出现的问题是"议价订单忘了填商品快照"这种低级缺陷。
 *
 * <p>所以把对象的构造集中到这里：调用方只说清楚"我要一张什么订单"，
 * 工厂负责把对象补全成合法状态，返回后由调用方在同一事务里落库。
 * 这样"订单长什么样"只有一个知识源。
 *
 * <p>注意<b>不做持久化</b>：插入时机属于业务事务的一部分，由 Service 决定。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderFactory {

    /** @brief 直接购买 */
    public static final String ORIGIN_DIRECT = "DIRECT";

    /** @brief 议价成交 */
    public static final String ORIGIN_BARGAIN = "BARGAIN";

    /** @brief 初始状态：待支付 */
    public static final String STATUS_UNPAID = "UNPAID";

    private static final DateTimeFormatter ORDER_NO_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final UserClient userClient;

    /**
     * @brief 构造"直接购买"订单
     * @param product 商品快照
     * @param buyerId 买家 id
     * @return 待落库的订单
     */
    public Order direct(ProductSnapshot product, Long buyerId) {
        return build(product, buyerId, product.price(), ORIGIN_DIRECT, null);
    }

    /**
     * @brief 构造"议价成交"订单
     * @param product 商品快照
     * @param buyerId 买家 id
     * @param amount 成交金额（等于报价）
     * @param offerId 报价单 id（唯一索引防同一报价重复成单）
     * @return 待落库的订单
     */
    public Order bargain(ProductSnapshot product, Long buyerId, BigDecimal amount, Long offerId) {
        return build(product, buyerId, amount, ORIGIN_BARGAIN, offerId);
    }

    /**
     * @brief 统一构造逻辑
     * @param product 商品快照
     * @param buyerId 买家 id
     * @param amount 成交金额
     * @param origin 来源
     * @param offerId 报价单 id，直接购买为 null
     * @return 订单
     */
    private Order build(ProductSnapshot product, Long buyerId, BigDecimal amount, String origin, Long offerId) {
        Order order = new Order();
        order.setOrderNo(nextOrderNo());
        order.setProductId(product.id());
        order.setBuyerId(buyerId);
        order.setSellerId(product.sellerId());
        order.setProductTitle(product.title());
        order.setProductCover(product.coverUrl());
        order.setAmount(amount);
        order.setOrigin(origin);
        order.setOfferId(offerId);
        order.setStatus(STATUS_UNPAID);
        // 显式写创建时间：超时取消任务按 create_time 计算，依赖数据库默认值
        // 在时区配置不一致时会"刚下单就被判超时"
        order.setCreateTime(LocalDateTime.now());
        fillNicknames(order, buyerId, product.sellerId());
        return order;
    }

    /**
     * @brief 填充买卖双方昵称快照
     *
     * <p>用户改名后历史订单仍应显示成交时的昵称，所以这里刻意冗余一份。
     * 远程失败只是降级为 null，不影响下单主流程——昵称是展示信息，不是业务约束。
     *
     * @param order 订单
     * @param buyerId 买家 id
     * @param sellerId 卖家 id
     */
    private void fillNicknames(Order order, Long buyerId, Long sellerId) {
        try {
            Result<List<UserClient.UserBrief>> result = userClient.batch(buyerId + "," + sellerId);
            if (result != null && result.isSuccess() && result.getData() != null) {
                Map<Long, String> nicknames = result.getData().stream()
                        .collect(Collectors.toMap(UserClient.UserBrief::getId,
                                brief -> brief.getNickname() == null ? "" : brief.getNickname(), (a, b) -> a));
                order.setBuyerNickname(nicknames.get(buyerId));
                order.setSellerNickname(nicknames.get(sellerId));
            }
        } catch (Exception ex) {
            log.warn("填充订单昵称失败，快照降级为空：{}", ex.getMessage());
        }
    }

    /**
     * @brief 生成订单号：ORD + 秒级时间 + 8 位随机（共 25 位，列宽 32）
     *
     * 原先只有 4 位随机数，同一秒内约 120 单就有一半概率撞上 {@code uk_order_no}；
     * 扩到 8 位后同一秒内需要约 1 万单才会有同等概率，课程项目的并发量远达不到。
     * 万一撞上，唯一索引会让插入失败、事务回滚并解锁商品，不会产生脏数据。
     *
     * @return 订单号
     */
    private String nextOrderNo() {
        return "ORD" + LocalDateTime.now().format(ORDER_NO_TIME)
                + String.format("%08d", ThreadLocalRandom.current().nextInt(100_000_000));
    }
}
