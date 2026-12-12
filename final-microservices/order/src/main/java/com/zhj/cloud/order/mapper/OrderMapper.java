package com.zhj.cloud.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhj.cloud.order.entity.Order;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/**
 * @brief 订单 Mapper
 *
 * <p>所有状态流转都是条件更新：{@code WHERE id=? AND status=?}。
 * 影响行数为 0 表示状态已被并发修改（例如重复支付、超时取消与支付撞车）。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public interface OrderMapper extends BaseMapper<Order> {

    /**
     * @brief 抢占支付权：UNPAID → PAYING
     *
     * 同一订单的并发支付只有一个请求能抢到；超时取消与用户取消都只认 UNPAID，
     * 因此支付进行中的订单不会被取消，消除了"扣了款订单却被取消"的竞态。
     *
     * @param id 订单 id
     * @param buyerId 买家 id（再次限定归属）
     * @return 影响行数，0 表示状态已变更或正在支付
     */
    @Update("UPDATE `order` SET status = 'PAYING' "
            + "WHERE id = #{id} AND buyer_id = #{buyerId} AND status = 'UNPAID'")
    int claimPaying(@Param("id") Long id, @Param("buyerId") Long buyerId);

    /**
     * @brief 释放支付权：PAYING → UNPAID（仅用于扣款未成功的情况）
     * @param id 订单 id
     * @return 影响行数
     */
    @Update("UPDATE `order` SET status = 'UNPAID' WHERE id = #{id} AND status = 'PAYING'")
    int releasePaying(@Param("id") Long id);

    /**
     * @brief 支付失败并已退款：PAYING → CANCELLED
     *
     * 扣款成功后又失败的订单不能回到 UNPAID：{@code orderNo:PAY} 幂等键已被占用，
     * 再次支付会被钱包当作重复请求忽略，等于不付钱就能成交。
     *
     * @param id 订单 id
     * @param reason 取消原因
     * @return 影响行数
     */
    @Update("UPDATE `order` SET status = 'CANCELLED', cancel_reason = #{reason} "
            + "WHERE id = #{id} AND status = 'PAYING'")
    int markPayFailed(@Param("id") Long id, @Param("reason") String reason);

    /**
     * @brief 标记已支付：PAYING → PAID
     * @param id 订单 id
     * @param payTime 支付时间
     * @return 影响行数
     */
    @Update("UPDATE `order` SET status = 'PAID', pay_time = #{payTime} "
            + "WHERE id = #{id} AND status = 'PAYING'")
    int markPaid(@Param("id") Long id, @Param("payTime") LocalDateTime payTime);

    /**
     * @brief 标记已发货
     * @param id 订单 id
     * @param shipTime 发货时间
     * @return 影响行数
     */
    @Update("UPDATE `order` SET status = 'SHIPPED', ship_time = #{shipTime} "
            + "WHERE id = #{id} AND status = 'PAID'")
    int markShipped(@Param("id") Long id, @Param("shipTime") LocalDateTime shipTime);

    /**
     * @brief 标记已完成
     * @param id 订单 id
     * @param finishTime 完成时间
     * @return 影响行数
     */
    @Update("UPDATE `order` SET status = 'COMPLETED', finish_time = #{finishTime} "
            + "WHERE id = #{id} AND status = 'SHIPPED'")
    int markCompleted(@Param("id") Long id, @Param("finishTime") LocalDateTime finishTime);

    /**
     * @brief 标记已取消
     * @param id 订单 id
     * @param reason 取消原因
     * @return 影响行数
     */
    @Update("UPDATE `order` SET status = 'CANCELLED', cancel_reason = #{reason} "
            + "WHERE id = #{id} AND status = 'UNPAID'")
    int markCancelled(@Param("id") Long id, @Param("reason") String reason);

    /**
     * @brief 查询超时未支付订单 id
     * @param deadline 创建时间早于此值即视为超时
     * @param limit 批量上限
     * @return 订单 id 列表
     */
    @Select("SELECT id FROM `order` WHERE status = 'UNPAID' AND create_time <= #{deadline} "
            + "ORDER BY id LIMIT #{limit}")
    List<Long> findTimeoutIds(@Param("deadline") LocalDateTime deadline, @Param("limit") int limit);
}
