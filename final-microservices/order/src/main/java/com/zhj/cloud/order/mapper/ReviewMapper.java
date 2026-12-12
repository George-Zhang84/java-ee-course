package com.zhj.cloud.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhj.cloud.order.entity.Review;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;

/**
 * @brief 评价 Mapper
 *
 * <p>{@code uk_order_reviewer} 唯一索引是并发重复评价的最终防线：
 * 先查一次只是为了给出友好提示，真正的"只允许一次"由数据库保证。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public interface ReviewMapper extends BaseMapper<Review> {

    /**
     * @brief 查询某用户在一批订单里已评价过的订单 id
     *
     * <p>订单列表页需要给每条订单标注"是否已评价"，逐条查会产生 N+1，
     * 这里一次 IN 查询解决。
     *
     * @param reviewerId 评价人 id
     * @param orderIds 订单 id 集合
     * @return 已评价的订单 id
     */
    @Select("<script>SELECT order_id FROM review WHERE reviewer_id = #{reviewerId} AND order_id IN "
            + "<foreach collection='orderIds' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + "</script>")
    List<Long> selectReviewedOrderIds(@Param("reviewerId") Long reviewerId,
                                      @Param("orderIds") Collection<Long> orderIds);

    /**
     * @brief 统计某商品的买家评价数
     * @param productId 商品 id
     * @return 条数
     */
    @Select("SELECT COUNT(*) FROM review WHERE product_id = #{productId} AND reviewer_role = 'BUYER'")
    long countByProduct(@Param("productId") Long productId);
}
