package com.zhj.cloud.wallet.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhj.cloud.wallet.entity.WalletLog;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;

/**
 * @brief 资金流水 Mapper
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public interface WalletLogMapper extends BaseMapper<WalletLog> {

    /**
     * @brief 累计收入
     * @param userId 用户 id
     * @return 收入合计
     */
    @Select("SELECT COALESCE(SUM(amount), 0) FROM wallet_log WHERE user_id = #{userId} AND amount > 0")
    BigDecimal sumIncome(@Param("userId") Long userId);

    /**
     * @brief 累计支出（返回负数）
     * @param userId 用户 id
     * @return 支出合计（负值）
     */
    @Select("SELECT COALESCE(SUM(amount), 0) FROM wallet_log WHERE user_id = #{userId} AND amount < 0")
    BigDecimal sumExpense(@Param("userId") Long userId);
}
