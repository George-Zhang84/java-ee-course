package com.zhj.cloud.product.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhj.cloud.product.entity.Product;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * @brief 商品 Mapper
 *
 * 所有状态流转都用<b>条件更新（CAS）</b>而不是"先查后改"：
 * 影响行数为 0 即表示状态已被并发修改，调用方据此判定失败。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public interface ProductMapper extends BaseMapper<Product> {

    /**
     * @brief 锁定商品（下单/议价成交）
     * @param id 商品 id
     * @return 影响行数，0 表示已被他人锁定或已下架
     */
    @Update("UPDATE product SET status = 'LOCKED', update_time = NOW() "
            + "WHERE id = #{id} AND status = 'ON_SALE' AND deleted = 0")
    int lock(@Param("id") Long id);

    /**
     * @brief 解锁商品（订单取消回滚）
     * @param id 商品 id
     * @return 影响行数
     */
    @Update("UPDATE product SET status = 'ON_SALE', update_time = NOW() "
            + "WHERE id = #{id} AND status = 'LOCKED' AND deleted = 0")
    int unlock(@Param("id") Long id);

    /**
     * @brief 标记售出（支付成功）
     * @param id 商品 id
     * @return 影响行数
     */
    @Update("UPDATE product SET status = 'SOLD', update_time = NOW() "
            + "WHERE id = #{id} AND status = 'LOCKED' AND deleted = 0")
    int markSold(@Param("id") Long id);

    /**
     * @brief 浏览量 +1（原子自增，避免读改写丢更新）
     * @param id 商品 id
     * @return 影响行数
     */
    @Update("UPDATE product SET views = views + 1 WHERE id = #{id} AND deleted = 0")
    int incrementViews(@Param("id") Long id);
}
