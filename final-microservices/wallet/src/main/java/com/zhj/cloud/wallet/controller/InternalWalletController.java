package com.zhj.cloud.wallet.controller;

import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.wallet.dto.WalletBalanceRow;
import com.zhj.cloud.wallet.dto.WalletOpRequest;
import com.zhj.cloud.wallet.service.WalletService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * @brief 内部钱包接口（供 order / user 服务调用）
 *
 * 必须带内部签名，网关不转发 {@code /internal/**}。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@RestController
@RequestMapping("/internal/wallet")
@RequiredArgsConstructor
public class InternalWalletController {

    /** @brief 单次批量上限 */
    private static final int MAX_BATCH = 100;

    private final WalletService walletService;

    /**
     * @brief 幂等扣款
     * @param request 扣款请求
     * @return 空响应
     */
    @PostMapping("/deduct")
    public Result<Void> deduct(@Valid @RequestBody WalletOpRequest request) {
        walletService.deduct(request);
        return Result.ok();
    }

    /**
     * @brief 幂等入账
     * @param request 入账请求
     * @return 空响应
     */
    @PostMapping("/credit")
    public Result<Void> credit(@Valid @RequestBody WalletOpRequest request) {
        walletService.credit(request);
        return Result.ok();
    }

    /**
     * @brief 批量查询余额
     * @param userIds 逗号分隔的用户 id
     * @return 余额列表
     */
    @GetMapping("/batch")
    public Result<List<WalletBalanceRow>> batch(@RequestParam("userIds") String userIds) {
        List<Long> ids = new ArrayList<>();
        Arrays.stream(userIds.split(","))
                .map(String::trim)
                .filter(item -> !item.isEmpty())
                .limit(MAX_BATCH)
                .forEach(item -> {
                    try {
                        ids.add(Long.valueOf(item));
                    } catch (NumberFormatException ignored) {
                        // 忽略非法 id
                    }
                });
        return Result.ok(walletService.balances(ids));
    }
}
