package com.zhj.cloud.wallet.service;

import com.zhj.cloud.common.result.PageResult;
import com.zhj.cloud.wallet.dto.WalletBalanceRow;
import com.zhj.cloud.wallet.dto.WalletLogResponse;
import com.zhj.cloud.wallet.dto.WalletOpRequest;
import com.zhj.cloud.wallet.dto.WalletResponse;

import java.math.BigDecimal;
import java.util.List;

/**
 * @brief 钱包服务
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public interface WalletService {

    /**
     * @brief 钱包概览（余额 + 累计收支）
     * @return 概览
     */
    WalletResponse info();

    /**
     * @brief 模拟充值
     * @param amount 金额
     */
    void recharge(BigDecimal amount);

    /**
     * @brief 流水分页
     * @param page 页码
     * @param size 每页条数
     * @return 分页结果
     */
    PageResult<WalletLogResponse> pageLogs(int page, int size);

    /**
     * @brief 幂等扣款（内部接口）
     * @param request 扣款请求
     */
    void deduct(WalletOpRequest request);

    /**
     * @brief 幂等入账（内部接口）
     * @param request 入账请求
     */
    void credit(WalletOpRequest request);

    /**
     * @brief 批量查询余额（内部接口）
     * @param userIds 用户 id 列表
     * @return 余额列表
     */
    List<WalletBalanceRow> balances(List<Long> userIds);
}
