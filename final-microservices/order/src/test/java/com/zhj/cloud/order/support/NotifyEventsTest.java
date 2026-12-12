package com.zhj.cloud.order.support;

import com.zhj.cloud.order.dto.NotifyEvent;
import com.zhj.cloud.order.entity.BargainOffer;
import com.zhj.cloud.order.entity.Order;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * @brief 通知文案工厂单元测试
 *
 * <p>选择这个类做单测的理由：它是纯静态工厂，不依赖 Spring 容器与数据库，
 * 而"哪个事件通知谁"恰恰是最容易改错、又最容易被人工测试遗漏的地方
 * （通知发错人不会报错，只会让人莫名其妙收到别人的消息）。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
class NotifyEventsTest {

    /**
     * @brief 构造测试用订单
     * @return 订单
     */
    private Order sampleOrder() {
        Order order = new Order();
        order.setId(9L);
        order.setOrderNo("ORD202612120001");
        order.setProductTitle("机械键盘 青轴 87 键");
        order.setBuyerId(3L);
        order.setSellerId(5L);
        order.setAmount(new BigDecimal("150.00"));
        return order;
    }

    @Test
    @DisplayName("订单创建只通知卖家")
    void orderCreatedNotifiesSellerOnly() {
        NotifyEvent event = NotifyEvents.orderEvent("ORDER_CREATED", sampleOrder());
        assertEquals(1, event.targets().size());
        assertEquals(5L, event.targets().get(0).userId());
        assertTrue(event.targets().get(0).content().contains("150.00"));
    }

    @Test
    @DisplayName("支付成功同时通知买卖双方")
    void orderPaidNotifiesBothParties() {
        NotifyEvent event = NotifyEvents.orderEvent("ORDER_PAID", sampleOrder());
        assertEquals(2, event.targets().size());
        List<Long> receivers = event.targets().stream().map(t -> t.userId()).toList();
        assertTrue(receivers.contains(3L));
        assertTrue(receivers.contains(5L));
        assertEquals(9L, event.bizId());
    }

    @Test
    @DisplayName("未知事件不产生投递目标（但仍可标记已投递）")
    void unknownEventHasNoTargets() {
        NotifyEvent event = NotifyEvents.orderEvent("SOMETHING_NEW", sampleOrder());
        assertNotNull(event);
        assertTrue(event.targets().isEmpty());
    }

    @Test
    @DisplayName("议价自动成交同时通知卖家和买家")
    void autoAcceptedOfferNotifiesBoth() {
        BargainOffer offer = new BargainOffer();
        offer.setId(7L);
        offer.setBuyerId(4L);
        offer.setSellerId(6L);
        offer.setOfferPrice(new BigDecimal("260.00"));
        NotifyEvent event = NotifyEvents.bargainEvent("OFFER_AUTO_ACCEPTED", offer, "捷安特山地车 26 寸", 12L);
        assertEquals(2, event.targets().size());
        // 成交后 bizId 指向订单，前端点击通知能直接跳到订单详情
        assertEquals(12L, event.bizId());
    }
}
