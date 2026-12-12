package com.zhj.cloud.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * @brief 议价报价单实体（order_db.bargain_offer）
 *
 * <p>议价是本系统的特色功能：买家对某件商品出价，卖家可以接受、拒绝，或者等 24 小时自动过期。
 * 报价单与订单同库，是因为"接受报价"必须在本地事务里同时完成
 * 「报价单 PENDING→ACCEPTED」与「插入订单」两件事，跨库就无法用一个事务保证。
 *
 * <p>状态机：PENDING → ACCEPTED / REJECTED / CANCELLED / EXPIRED，终态不可逆。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@TableName("bargain_offer")
public class BargainOffer {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long productId;

    private Long buyerId;

    private Long sellerId;

    /** @brief 出价金额（必须低于挂牌价） */
    private BigDecimal offerPrice;

    /** @brief 买家留言 */
    private String message;

    /** @brief PENDING / ACCEPTED / REJECTED / CANCELLED / EXPIRED */
    private String status;

    /** @brief 过期时间（创建后 24 小时） */
    private LocalDateTime expireTime;

    /** @brief 处理时间 */
    private LocalDateTime handledTime;

    private LocalDateTime createTime;
}
