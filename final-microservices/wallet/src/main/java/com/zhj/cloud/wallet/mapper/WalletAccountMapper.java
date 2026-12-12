package com.zhj.cloud.wallet.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhj.cloud.wallet.dto.WalletBalanceRow;
import com.zhj.cloud.wallet.entity.WalletAccount;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

/**
 * @brief 钱包账户 Mapper
 *
 * 所有金额变动都是"一条 SQL 完成"，不读出来再写回去：
 * <ul>
 *   <li>扣款：{@code WHERE balance >= amount} 原子判断，失败即余额不足；</li>
 *   <li>入账：{@code balance = balance + amount} 原子累加。</li>
 * </ul>
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public interface WalletAccountMapper extends BaseMapper<WalletAccount> {

    /**
     * @brief 懒创建账户（已存在则忽略）
     * @param userId 用户 id
     * @return 影响行数
     */
    @Insert("INSERT IGNORE INTO wallet_account (user_id, balance) VALUES (#{userId}, 0.00)")
    int ensureAccount(@Param("userId") Long userId);

    /**
     * @brief 原子扣款，余额不足时影响 0 行
     * @param userId 用户 id
     * @param amount 金额（正数）
     * @return 影响行数
     */
    @Update("UPDATE wallet_account SET balance = balance - #{amount}, version = version + 1 "
            + "WHERE user_id = #{userId} AND balance >= #{amount}")
    int deduct(@Param("userId") Long userId, @Param("amount") BigDecimal amount);

    /**
     * @brief 原子入账
     * @param userId 用户 id
     * @param amount 金额（正数）
     * @return 影响行数
     */
    @Update("UPDATE wallet_account SET balance = balance + #{amount}, version = version + 1 "
            + "WHERE user_id = #{userId}")
    int credit(@Param("userId") Long userId, @Param("amount") BigDecimal amount);

    /**
     * @brief 查询余额
     * @param userId 用户 id
     * @return 余额，账户不存在返回 null
     */
    @Select("SELECT balance FROM wallet_account WHERE user_id = #{userId}")
    BigDecimal selectBalance(@Param("userId") Long userId);

    /**
     * @brief 批量查询余额（管理端用户列表用）
     * @param userIds 用户 id 集合
     * @return 余额列表
     */
    @Select("<script>SELECT user_id AS userId, balance FROM wallet_account WHERE user_id IN "
            + "<foreach collection='userIds' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + "</script>")
    List<WalletBalanceRow> selectBalances(@Param("userIds") Collection<Long> userIds);
}
