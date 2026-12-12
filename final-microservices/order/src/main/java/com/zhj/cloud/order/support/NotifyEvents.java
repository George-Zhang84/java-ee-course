package com.zhj.cloud.order.support;

import com.zhj.cloud.order.dto.NotifyEvent;
import com.zhj.cloud.order.dto.NotifyTarget;
import com.zhj.cloud.order.entity.BargainOffer;
import com.zhj.cloud.order.entity.Order;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * @brief 通知事件工厂（文案集中管理）
 *
 * <p>把"哪个事件该通知谁、说什么话"从业务流程里抽出来，好处有三：
 * <ol>
 *   <li>业务流程只表达"发生了什么"（{@code ORDER_PAID}），不关心措辞；</li>
 *   <li>改文案不必翻业务代码，也不必重新理解状态机；</li>
 *   <li>同一事件永远只有一份文案，不会出现"支付页说 A、消息中心说 B"。</li>
 * </ol>
 *
 * <p>纯静态工厂：不依赖任何容器组件，便于单元测试。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public final class NotifyEvents {

    /** @brief 金额展示保留两位 */
    private static final String AMOUNT_FORMAT = "%.2f";

    private NotifyEvents() {
    }

    /**
     * @brief 订单事件的通知内容
     * @param eventType 事件类型
     * @param order 订单
     * @return 通知事件
     */
    public static NotifyEvent orderEvent(String eventType, Order order) {
        List<NotifyTarget> targets = new ArrayList<>();
        String title = order.getProductTitle() == null ? "商品" : order.getProductTitle();
        String amount = money(order.getAmount());

        switch (eventType) {
            case "ORDER_CREATED" -> targets.add(new NotifyTarget(order.getSellerId(), "ORDER",
                    "有新的订单", "「" + title + "」已被下单，金额 " + amount + " 元，等待买家付款"));
            case "ORDER_PAID" -> {
                targets.add(new NotifyTarget(order.getSellerId(), "ORDER",
                        "订单已支付", "「" + title + "」买家已付款 " + amount + " 元，请尽快发货"));
                targets.add(new NotifyTarget(order.getBuyerId(), "ORDER",
                        "支付成功", "订单 " + order.getOrderNo() + " 支付 " + amount + " 元成功，等待卖家发货"));
            }
            case "ORDER_SHIPPED" -> targets.add(new NotifyTarget(order.getBuyerId(), "ORDER",
                    "卖家已发货", "「" + title + "」卖家已发货，收到后请确认收货"));
            case "ORDER_COMPLETED" -> targets.add(new NotifyTarget(order.getSellerId(), "ORDER",
                    "买家已确认收货", "订单 " + order.getOrderNo() + " 已完成，款项 " + amount + " 元已入账"));
            case "ORDER_CANCELLED" -> {
                targets.add(new NotifyTarget(order.getBuyerId(), "ORDER",
                        "订单已取消", "订单 " + order.getOrderNo() + " 已取消，商品已重新上架"));
                targets.add(new NotifyTarget(order.getSellerId(), "ORDER",
                        "订单已取消", "订单 " + order.getOrderNo() + " 已被取消，商品已重新上架"));
            }
            case "ORDER_TIMEOUT" -> {
                targets.add(new NotifyTarget(order.getBuyerId(), "ORDER",
                        "订单超时已取消", "订单 " + order.getOrderNo() + " 超过 15 分钟未支付，已自动取消"));
                targets.add(new NotifyTarget(order.getSellerId(), "ORDER",
                        "订单超时已取消", "订单 " + order.getOrderNo() + " 买家超时未付款，商品已重新上架"));
            }
            default -> {
                // 未知事件不产生通知，但事件本身仍会标记为已投递，避免无意义重试
            }
        }
        return new NotifyEvent(eventType, order.getId(), "order:" + order.getOrderNo(), targets);
    }

    /**
     * @brief 议价事件的通知内容
     * @param eventType 事件类型
     * @param offer 报价单
     * @param productTitle 商品标题
     * @param orderId 成交订单 id（未成交为 null）
     * @return 通知事件
     */
    public static NotifyEvent bargainEvent(String eventType, BargainOffer offer,
                                           String productTitle, Long orderId) {
        List<NotifyTarget> targets = new ArrayList<>();
        String title = productTitle == null ? "商品" : productTitle;
        String price = money(offer.getOfferPrice());

        switch (eventType) {
            case "OFFER_CREATED" -> targets.add(new NotifyTarget(offer.getSellerId(), "BARGAIN",
                    "收到新的还价", "买家对「" + title + "」出价 " + price + " 元"));
            case "OFFER_ACCEPTED" -> targets.add(new NotifyTarget(offer.getBuyerId(), "BARGAIN",
                    "卖家接受了你的还价", "「" + title + "」以 " + price + " 元成交，请尽快支付"));
            case "OFFER_AUTO_ACCEPTED" -> {
                targets.add(new NotifyTarget(offer.getSellerId(), "BARGAIN",
                        "报价已自动成交", "「" + title + "」收到达到底价的报价 " + price + " 元，已生成订单"));
                targets.add(new NotifyTarget(offer.getBuyerId(), "BARGAIN",
                        "已自动成交", "你的出价达到卖家底价，「" + title + "」订单已生成，请尽快支付"));
            }
            case "OFFER_REJECTED" -> targets.add(new NotifyTarget(offer.getBuyerId(), "BARGAIN",
                    "卖家拒绝了你的还价", "「" + title + "」你可以调整价格后再次出价"));
            case "OFFER_EXPIRED" -> {
                targets.add(new NotifyTarget(offer.getBuyerId(), "BARGAIN",
                        "还价已过期", "卖家超过 24 小时未处理你对「" + title + "」的报价，可重新出价"));
                targets.add(new NotifyTarget(offer.getSellerId(), "BARGAIN",
                        "还价已过期", "你对「" + title + "」的一条报价未及时处理，已自动过期"));
            }
            default -> {
                // 同上：未知事件不通知
            }
        }
        Long bizId = orderId != null ? orderId : offer.getId();
        return new NotifyEvent(eventType, bizId, "offer:" + offer.getId(), targets);
    }

    /**
     * @brief 评价事件的通知内容
     * @param order 订单
     * @param revieweeId 被评价人
     * @param score 评分
     * @return 通知事件
     */
    public static NotifyEvent reviewEvent(Order order, Long revieweeId, int score) {
        List<NotifyTarget> targets = List.of(new NotifyTarget(revieweeId, "ORDER",
                "收到新的评价", "订单 " + order.getOrderNo() + " 收到 " + score + " 星评价"));
        return new NotifyEvent("REVIEW_CREATED", order.getId(), "review:" + order.getOrderNo(), targets);
    }

    /**
     * @brief 金额格式化
     * @param amount 金额
     * @return 两位小数字符串
     */
    private static String money(BigDecimal amount) {
        return amount == null ? "0.00" : String.format(AMOUNT_FORMAT, amount);
    }
}
