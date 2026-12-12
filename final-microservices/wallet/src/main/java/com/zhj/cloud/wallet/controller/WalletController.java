package com.zhj.cloud.wallet.controller;

import com.zhj.cloud.common.annotation.RequirePermission;
import com.zhj.cloud.common.result.PageResult;
import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.wallet.dto.RechargeRequest;
import com.zhj.cloud.wallet.dto.WalletLogResponse;
import com.zhj.cloud.wallet.dto.WalletResponse;
import com.zhj.cloud.wallet.service.WalletService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * @brief 钱包接口
 *
 * 充值为演示用的模拟充值（无第三方支付渠道），生产需接入支付并对账。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@RestController
@RequestMapping("/api/wallet")
@RequiredArgsConstructor
public class WalletController {

    private final WalletService walletService;

    /**
     * @brief 钱包概览
     * @return 余额与累计收支
     */
    @GetMapping
    public Result<WalletResponse> info() {
        return Result.ok(walletService.info());
    }

    /**
     * @brief 模拟充值
     * @param request 充值请求
     * @return 提示信息
     */
    @RequirePermission("wallet:recharge")
    @PostMapping("/recharge")
    public Result<Void> recharge(@Valid @RequestBody RechargeRequest request) {
        walletService.recharge(request.getAmount());
        return Result.ok("充值成功", null);
    }

    /**
     * @brief 资金流水分页
     * @param page 页码
     * @param size 每页条数
     * @return 分页结果
     */
    @GetMapping("/logs")
    public Result<PageResult<WalletLogResponse>> logs(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(walletService.pageLogs(page, size));
    }
}
