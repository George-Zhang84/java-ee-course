package com.zhj.cloud.user.client;

import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.user.dto.UserBalance;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * @brief 钱包服务 Feign 客户端
 *
 * 余额已从 user_db 迁到 wallet_db，管理端用户列表的余额通过这里批量补齐；
 * wallet 不可用时余额显示为 0，不影响用户管理本身。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@FeignClient(name = "trade-wallet")
public interface WalletClient {

    /**
     * @brief 批量查询余额
     * @param userIds 逗号分隔的用户 id
     * @return 余额列表
     */
    @GetMapping("/internal/wallet/batch")
    Result<List<UserBalance>> batch(@RequestParam("userIds") String userIds);
}
