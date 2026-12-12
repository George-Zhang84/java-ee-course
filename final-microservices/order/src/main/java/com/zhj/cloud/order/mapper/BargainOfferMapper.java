package com.zhj.cloud.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhj.cloud.order.entity.BargainOffer;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/**
 * @brief 议价报价单 Mapper
 *
 * <p>三条关键 SQL：
 * <ul>
 *   <li>{@code markHandled}：CAS 状态流转，0 行表示已被处理或已过期，是防重复成交的唯一闸门；</li>
 *   <li>{@code countPending}：同一买家对同一商品只允许一条待处理报价；</li>
 *   <li>{@code selectExpired}：超时任务扫描，配合 {@code markHandled} 把 PENDING 置为 EXPIRED。</li>
 * </ul>
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public interface BargainOfferMapper extends BaseMapper<BargainOffer> {

    /**
     * @brief 统计待处理报价数
     * @param productId 商品 id
     * @param buyerId 买家 id
     * @return 待处理条数
     */
    @Select("SELECT COUNT(*) FROM bargain_offer "
            + "WHERE product_id = #{productId} AND buyer_id = #{buyerId} AND status = 'PENDING'")
    int countPending(@Param("productId") Long productId, @Param("buyerId") Long buyerId);

    /**
     * @brief 统计买家对某商品的累计出价次数（含已结束的）
     * @param productId 商品 id
     * @param buyerId 买家 id
     * @return 累计次数
     */
    @Select("SELECT COUNT(*) FROM bargain_offer WHERE product_id = #{productId} AND buyer_id = #{buyerId}")
    int countTotal(@Param("productId") Long productId, @Param("buyerId") Long buyerId);

    /**
     * @brief CAS 处理报价单（仅 PENDING 可流转）
     * @param id 报价单 id
     * @param status 目标状态
     * @param handledTime 处理时间
     * @return 影响行数，0 表示状态已变更
     */
    @Update("UPDATE bargain_offer SET status = #{status}, handled_time = #{handledTime} "
            + "WHERE id = #{id} AND status = 'PENDING'")
    int markHandled(@Param("id") Long id, @Param("status") String status,
                    @Param("handledTime") LocalDateTime handledTime);

    /**
     * @brief CAS 接受报价单：仅 PENDING 且未过期可成交
     *
     * 与 {@link #markHandled} 分开：过期扫描也走 markHandled（目标 EXPIRED），
     * 那条路径不能带"未过期"条件。超时任务每轮有间隔，这里在 SQL 层再卡一次
     * {@code expire_time > NOW()}，避免卖家在"已过期但还没被扫到"的窗口里成交。
     *
     * @param id 报价单 id
     * @param handledTime 处理时间
     * @return 影响行数，0 表示已处理或已过期
     */
    @Update("UPDATE bargain_offer SET status = 'ACCEPTED', handled_time = #{handledTime} "
            + "WHERE id = #{id} AND status = 'PENDING' AND expire_time > NOW()")
    int markAccepted(@Param("id") Long id, @Param("handledTime") LocalDateTime handledTime);

    /**
     * @brief 查询已过期但仍是 PENDING 的报价单
     * @param now 当前时间
     * @param limit 批量上限
     * @return 报价单列表
     */
    @Select("SELECT * FROM bargain_offer WHERE status = 'PENDING' AND expire_time <= #{now} "
            + "ORDER BY id LIMIT #{limit}")
    List<BargainOffer> selectExpired(@Param("now") LocalDateTime now, @Param("limit") int limit);
}
