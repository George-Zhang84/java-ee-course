package com.zhj.cloud.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * @brief 订单评价实体（order_db.review）
 *
 * <p>评价挂在订单上而不是商品上：一笔订单最多产生两条评价（买家评卖家、卖家评买家），
 * 由唯一索引 {@code uk_order_reviewer(order_id, reviewer_id)} 保证同一方只能评一次。
 * 商品详情页展示的评价是"这笔商品的所有买家评价"。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@TableName("review")
public class Review {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long orderId;

    private Long productId;

    /** @brief 评价人 */
    private Long reviewerId;

    /** @brief 被评价人（买卖双方互为被评价人） */
    private Long revieweeId;

    /** @brief BUYER / SELLER */
    private String reviewerRole;

    /** @brief 1~5 星 */
    private Integer score;

    private String content;

    private LocalDateTime createTime;
}
