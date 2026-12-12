package com.zhj.cloud.product.mapper;

import com.zhj.cloud.product.dto.CategoryStat;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * @brief 商品统计 Mapper（数据看板专用，只读聚合）
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public interface ProductStatsMapper {

    /**
     * @brief 在售商品数
     * @return 数量
     */
    @Select("SELECT COUNT(*) FROM product WHERE deleted = 0 AND status = 'ON_SALE'")
    long countOnSale();

    /**
     * @brief 待审核商品数
     * @return 数量
     */
    @Select("SELECT COUNT(*) FROM product WHERE deleted = 0 AND status = 'PENDING'")
    long countPending();

    /**
     * @brief 各分类商品数量（同库 join，未删除商品）
     * @return 分类统计，按数量降序
     */
    @Select("SELECT c.name AS name, COUNT(p.id) AS productCount FROM category c "
            + "LEFT JOIN product p ON p.category_id = c.id AND p.deleted = 0 "
            + "GROUP BY c.id, c.name ORDER BY productCount DESC, c.id")
    List<CategoryStat> categoryStats();
}
