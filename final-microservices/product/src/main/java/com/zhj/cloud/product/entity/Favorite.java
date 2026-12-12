package com.zhj.cloud.product.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * @brief 收藏（product_db.favorite）
 *
 * 唯一索引 {@code uk_user_product} 天然保证幂等：重复收藏不会产生第二条记录。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@TableName("favorite")
public class Favorite {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long productId;

    private LocalDateTime createTime;
}
