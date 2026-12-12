package com.zhj.cloud.wallet.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhj.cloud.common.exception.BizException;
import com.zhj.cloud.common.result.PageResult;
import com.zhj.cloud.common.result.ResultCode;
import com.zhj.cloud.common.security.UserContext;
import com.zhj.cloud.wallet.dto.WalletBalanceRow;
import com.zhj.cloud.wallet.dto.WalletLogResponse;
import com.zhj.cloud.wallet.dto.WalletOpRequest;
import com.zhj.cloud.wallet.dto.WalletResponse;
import com.zhj.cloud.wallet.entity.IdempotencyRecord;
import com.zhj.cloud.wallet.entity.WalletLog;
import com.zhj.cloud.wallet.enums.WalletType;
import com.zhj.cloud.wallet.mapper.IdempotencyRecordMapper;
import com.zhj.cloud.wallet.mapper.WalletAccountMapper;
import com.zhj.cloud.wallet.mapper.WalletLogMapper;
import com.zhj.cloud.wallet.service.WalletService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * @brief 钱包服务实现
 *
 * 三条不变量：
 * <ol>
 *   <li><b>余额永不为负</b>：扣款是 {@code UPDATE ... WHERE balance >= amount}，不是先查后改；</li>
 *   <li><b>账实相符</b>：余额变动与流水写入在同一事务，且流水记录变动后余额；</li>
 *   <li><b>同笔业务只扣一次</b>：幂等键唯一索引裁决，重复请求直接返回成功。</li>
 * </ol>
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WalletServiceImpl implements WalletService {

    private final WalletAccountMapper accountMapper;
    private final WalletLogMapper logMapper;
    private final IdempotencyRecordMapper idempotencyMapper;

    @Override
    public WalletResponse info() {
        Long userId = requireUserId();
        accountMapper.ensureAccount(userId);
        BigDecimal balance = accountMapper.selectBalance(userId);
        BigDecimal income = logMapper.sumIncome(userId);
        BigDecimal expense = logMapper.sumExpense(userId);
        return WalletResponse.builder()
                .balance(balance == null ? BigDecimal.ZERO : balance)
                .totalIncome(income == null ? BigDecimal.ZERO : income)
                .totalExpense(expense == null ? BigDecimal.ZERO : expense.abs())
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void recharge(BigDecimal amount) {
        Long userId = requireUserId();
        accountMapper.ensureAccount(userId);
        int rows = accountMapper.credit(userId, amount);
        if (rows == 0) {
            throw new BizException(ResultCode.NOT_FOUND, "钱包账户不存在");
        }
        writeLog(userId, WalletType.RECHARGE, amount, "RECHARGE", null, "钱包充值");
        log.info("用户 {} 充值 {} 元", userId, amount);
    }

    @Override
    public PageResult<WalletLogResponse> pageLogs(int page, int size) {
        Long userId = requireUserId();
        int pageNo = Math.max(page, 1);
        int pageSize = size < 1 ? 10 : Math.min(size, 50);
        Page<WalletLog> result = logMapper.selectPage(new Page<>(pageNo, pageSize),
                Wrappers.<WalletLog>lambdaQuery()
                        .eq(WalletLog::getUserId, userId)
                        .orderByDesc(WalletLog::getCreateTime));
        List<WalletLogResponse> records = result.getRecords().stream()
                .map(WalletLogResponse::of)
                .toList();
        return PageResult.of(records, result.getTotal(), pageNo, pageSize);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deduct(WalletOpRequest request) {
        validate(request);
        accountMapper.ensureAccount(request.getUserId());
        if (!claimIdempotent(request.getIdemKey(), "DEDUCT")) {
            log.info("重复扣款请求已忽略 idemKey={}", request.getIdemKey());
            return;
        }
        int rows = accountMapper.deduct(request.getUserId(), request.getAmount());
        if (rows == 0) {
            // 余额不足：抛异常会让事务回滚，幂等记录随之回滚，调用方重试时会重新尝试
            throw new BizException(ResultCode.INSUFFICIENT_BALANCE);
        }
        writeLog(request.getUserId(), parseType(request.getType(), WalletType.PAY),
                request.getAmount().negate(), request.getBizType(), request.getBizId(),
                remarkOr(request.getRemark(), "订单支付"));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void credit(WalletOpRequest request) {
        validate(request);
        accountMapper.ensureAccount(request.getUserId());
        if (!claimIdempotent(request.getIdemKey(), "CREDIT")) {
            log.info("重复入账请求已忽略 idemKey={}", request.getIdemKey());
            return;
        }
        int rows = accountMapper.credit(request.getUserId(), request.getAmount());
        if (rows == 0) {
            throw new BizException(ResultCode.NOT_FOUND, "钱包账户不存在");
        }
        writeLog(request.getUserId(), parseType(request.getType(), WalletType.INCOME),
                request.getAmount(), request.getBizType(), request.getBizId(),
                remarkOr(request.getRemark(), "订单入账"));
    }

    @Override
    public List<WalletBalanceRow> balances(List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return List.of();
        }
        return accountMapper.selectBalances(userIds);
    }

    /**
     * @brief 抢占幂等键
     *
     * 插入成功 = 第一次处理；唯一键冲突 = 已处理过。用唯一索引而不是"先查再插"，
     * 因为在并发下"先查再插"两个请求都可能查到不存在。
     *
     * @param idemKey 幂等键
     * @param bizType 业务类型
     * @return 抢到返回 true
     */
    private boolean claimIdempotent(String idemKey, String bizType) {
        IdempotencyRecord record = new IdempotencyRecord();
        record.setIdemKey(idemKey);
        record.setBizType(bizType);
        try {
            idempotencyMapper.insert(record);
            return true;
        } catch (DuplicateKeyException ex) {
            return false;
        }
    }

    /**
     * @brief 写流水
     * @param userId 用户 id
     * @param type 流水类型
     * @param amount 金额（正负）
     * @param bizType 业务类型
     * @param bizId 业务 id
     * @param remark 备注
     */
    private void writeLog(Long userId, WalletType type, BigDecimal amount,
                          String bizType, Long bizId, String remark) {
        BigDecimal balanceAfter = accountMapper.selectBalance(userId);
        WalletLog entity = new WalletLog();
        entity.setUserId(userId);
        entity.setType(type.name());
        entity.setAmount(amount);
        entity.setBalanceAfter(balanceAfter == null ? BigDecimal.ZERO : balanceAfter);
        entity.setBizType(bizType);
        entity.setBizId(bizId);
        entity.setRemark(remark);
        logMapper.insert(entity);
    }

    /**
     * @brief 参数校验
     * @param request 请求
     */
    private void validate(WalletOpRequest request) {
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(ResultCode.PARAM_ERROR, "金额必须大于 0");
        }
        if (request.getIdemKey() == null || request.getIdemKey().isBlank()) {
            throw new BizException(ResultCode.PARAM_ERROR, "幂等键不能为空");
        }
    }

    /**
     * @brief 解析流水类型
     * @param raw 原始值
     * @param fallback 兜底类型
     * @return 流水类型
     */
    private WalletType parseType(String raw, WalletType fallback) {
        try {
            return WalletType.valueOf(raw);
        } catch (IllegalArgumentException | NullPointerException ex) {
            return fallback;
        }
    }

    /**
     * @brief 备注兜底
     * @param remark 原始备注
     * @param fallback 兜底值
     * @return 备注
     */
    private String remarkOr(String remark, String fallback) {
        return remark == null || remark.isBlank() ? fallback : remark;
    }

    /**
     * @brief 取当前用户 id
     * @return 用户 id
     */
    private Long requireUserId() {
        Long userId = UserContext.userId();
        if (userId == null) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        return userId;
    }
}
