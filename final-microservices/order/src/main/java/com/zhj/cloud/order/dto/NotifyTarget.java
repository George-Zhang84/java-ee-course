package com.zhj.cloud.order.dto;

/**
 * @brief 站内通知投递目标
 *
 * <p>一条业务事件往往要通知多个人（例如支付成功：买家收到"支付成功"、卖家收到"订单已支付"）。
 * 每个目标独立一条记录，便于消费端按 {@code eventId+userId} 做幂等。
 *
 * @param userId  接收人
 * @param type    ORDER / BARGAIN / REVIEW，前端按类型显示图标
 * @param title   标题
 * @param content 正文
 * @author 张豪杰
 * @date 2026-12-12
 */
public record NotifyTarget(Long userId, String type, String title, String content) {
}
