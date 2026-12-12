package com.zhj.cloud.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * @brief 订单实体（order_db.order）
 *
 * 商品标题、封面、买卖双方昵称都是<b>下单时的快照</b>：
 * 商品后来被改价或用户改名，历史订单仍应显示成交时的样子。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@TableName("`order`")
public class Order {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String orderNo;

    private Long productId;

    private Long buyerId;

    private Long sellerId;

    private String productTitle;

    private String productCover;

    private String buyerNickname;

    private String sellerNickname;

    private BigDecimal amount;

    /** @brief DIRECT 直接购买 / BARGAIN 议价成交 */
    private String origin;

    private Long offerId;

    private String status;

    private LocalDateTime payTime;

    private LocalDateTime shipTime;

    private LocalDateTime finishTime;

    private String cancelReason;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
