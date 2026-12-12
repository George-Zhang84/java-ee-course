package com.zhj.cloud.order.dto;

import java.util.List;

/**
 * @brief 本地消息表里存放的通知事件
 *
 * <p><b>为什么把"要通知谁、说什么"写进 payload，而不是让 notify 服务自己查订阅读事件？</b>
 * 因为文案属于业务知识（"支付成功"还是"订单已支付"取决于角色和场景），
 * 放在生产者一侧可以保证同一个事件永远只有一种措辞；消费者只负责"存下来 + 去重"，
 * 依赖方向保持 order → notify 单向，notify 不需要回查订单。
 *
 * <p>{@code summary} 只用于日志与排障，不参与投递。
 *
 * @param eventType ORDER_CREATED / ORDER_PAID / ...
 * @param bizId     业务 id（订单 id 或报价单 id），前端点击通知跳转用
 * @param summary   一行摘要（人读）
 * @param targets   投递目标列表
 * @author 张豪杰
 * @date 2026-12-12
 */
public record NotifyEvent(String eventType, Long bizId, String summary, List<NotifyTarget> targets) {
}
