package com.zhj.cloud.product.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * @brief 商品实体（product_db.product）
 *
 * 状态机：{@code PENDING →(审核) ON_SALE →(下单) LOCKED →(支付) SOLD}，
 * 另有 {@code REJECTED}（驳回）、{@code OFF_SHELF}（下架）、{@code LOCKED →(取消) ON_SALE}（回滚）。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@TableName("product")
public class Product {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long sellerId;

    private Long categoryId;

    private String title;

    private String description;

    private BigDecimal price;

    /** @brief 卖家底价，仅卖家本人与管理员可见 */
    private BigDecimal minPrice;

    private Integer allowBargain;

    private String conditionLevel;

    private String location;

    private String coverUrl;

    private String status;

    private String auditRemark;

    private Integer views;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private Integer deleted;
}
