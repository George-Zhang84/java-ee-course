package com.zhj.cloud.order.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhj.cloud.common.exception.BizException;
import com.zhj.cloud.common.result.PageResult;
import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.common.result.ResultCode;
import com.zhj.cloud.common.security.LoginUser;
import com.zhj.cloud.common.security.UserContext;
import com.zhj.cloud.order.client.ProductClient;
import com.zhj.cloud.order.client.WalletClient;
import com.zhj.cloud.order.dto.OrderQuery;
import com.zhj.cloud.order.dto.OrderResponse;
import com.zhj.cloud.order.dto.ProductSnapshot;
import com.zhj.cloud.order.entity.Order;
import com.zhj.cloud.order.mapper.OrderMapper;
import com.zhj.cloud.order.mapper.ReviewMapper;
import com.zhj.cloud.order.service.OrderService;
import com.zhj.cloud.order.support.OrderFactory;
import com.zhj.cloud.order.support.OutboxWriter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * @brief 订单服务实现
 *
 * <p>下单与支付是本系统里唯一"跨三个服务"的流程，一致性策略见 {@code create}/{@code pay}：
 * <ul>
 *   <li><b>下单</b>：先远程 CAS 锁商品（product），再本地事务写订单 + outbox；写库失败则补偿解锁。</li>
 *   <li><b>支付</b>：先幂等扣款（wallet），再幂等入账（wallet），再标记售出（product），最后本地更新订单；
 *       中途失败则发起退款，保证"要么钱货两清，要么原样退回"。</li>
 * </ul>
 * 幂等键统一用 {@code orderNo:动作}，所以任何一步重试都不会重复扣钱。
 *
 * <p>通知不在业务线程里直接发：所有"该通知谁"的意图都写进本地消息表，
 * 由 {@code OutboxRelayTask} 异步投递到 notify 服务（见 {@link OutboxWriter}）。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private static final String STATUS_UNPAID = "UNPAID";
    private static final String STATUS_PAID = "PAID";
    private static final String STATUS_SHIPPED = "SHIPPED";
    private static final String STATUS_COMPLETED = "COMPLETED";

    private final OrderMapper orderMapper;

    private final ReviewMapper reviewMapper;

    private final ProductClient productClient;

    private final WalletClient walletClient;

    private final OutboxWriter outboxWriter;

    private final OrderFactory orderFactory;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderResponse create(Long productId) {
        Long buyerId = requireUserId();

        ProductSnapshot product = loadProduct(productId);
        // 已锁定与已下架要区分：前者是"来晚了"，提醒刷新；后者是"买不了"
        if ("LOCKED".equals(product.status())) {
            throw new BizException(ResultCode.STATE_CONFLICT, "商品已被他人下单，请刷新后重试");
        }
        if (!product.onSale()) {
            throw new BizException(ResultCode.NOT_FOUND, "商品不存在或已下架");
        }
        if (product.sellerId().equals(buyerId)) {
            throw new BizException(ResultCode.BUSINESS_ERROR, "不能购买自己发布的商品");
        }

        // 1. 远程 CAS 锁定商品（失败说明被别人抢先）
        boolean locked = callProduct(() -> productClient.lock(productId), "锁定商品");
        if (!locked) {
            throw new BizException(ResultCode.STATE_CONFLICT, "商品刚被他人下单，请刷新后重试");
        }

        try {
            // 2. 本地事务：订单 + outbox
            Order order = orderFactory.direct(product, buyerId);
            orderMapper.insert(order);
            outboxWriter.writeOrderEvent("ORDER_CREATED", order);
            log.info("下单成功 orderId={} productId={} buyerId={}", order.getId(), productId, buyerId);
            return toResponse(order, false);
        } catch (RuntimeException ex) {
            // 3. 补偿：订单没落库就把商品放回去
            safeUnlock(productId);
            throw ex;
        }
    }

    /**
     * @brief 支付：抢占 PAYING → 扣款 → 入账 → 售出 → PAID
     *
     * <p>状态机：{@code UNPAID → PAYING → PAID}。先用 CAS 抢到 PAYING，
     * 超时取消 / 用户取消都只认 UNPAID，因此支付过程中订单不会被并发取消；
     * 同一订单的重复点击也只有一个请求能进入扣款。
     * <ul>
     *   <li>扣款未成功（余额不足、钱包不可用）：退回 UNPAID，可直接重试。
     *       即使扣款实际已执行只是响应丢失，重试时 {@code orderNo:PAY} 幂等键会让钱包直接返回成功，不会重复扣；</li>
     *   <li>扣款成功但入账 / 售出失败：退款给买家并撤回卖家入账，订单置为 CANCELLED、商品解锁。
     *       不能退回 UNPAID，否则再次支付会被幂等键当作重复请求，等于免费成交。</li>
     * </ul>
     * 已知限制：进程在 PAYING 期间崩溃会让订单停留在 PAYING，需要人工处理。
     *
     * @param orderId 订单 id
     */
    @Override
    public void pay(Long orderId) {
        Order order = requireOrder(orderId);
        Long userId = requireUserId();
        if (!order.getBuyerId().equals(userId)) {
            throw new BizException(ResultCode.FORBIDDEN, "只能支付自己的订单");
        }
        if (!STATUS_UNPAID.equals(order.getStatus())) {
            throw new BizException(ResultCode.STATE_CONFLICT, "订单当前状态不允许支付");
        }
        // 0. 抢占支付权
        if (orderMapper.claimPaying(orderId, userId) == 0) {
            throw new BizException(ResultCode.STATE_CONFLICT, "订单状态已变更或正在支付，请刷新");
        }

        // 1. 幂等扣款；失败则释放支付权
        Result<Void> deduct;
        try {
            deduct = walletClient.deduct(walletCommand(order.getBuyerId(), order.getAmount(),
                    "PAY", order, ":PAY", "订单支付"));
        } catch (RuntimeException ex) {
            orderMapper.releasePaying(orderId);
            log.warn("扣款调用失败，订单退回待支付 orderId={}：{}", orderId, ex.getMessage());
            throw new BizException(ResultCode.SERVICE_UNAVAILABLE, "钱包服务暂时不可用，请稍后重试");
        }
        if (deduct == null || !deduct.isSuccess()) {
            orderMapper.releasePaying(orderId);
            throw new BizException(deduct == null ? ResultCode.SERVICE_UNAVAILABLE.getCode() : deduct.getCode(),
                    deduct == null ? "钱包服务暂时不可用" : deduct.getMessage());
        }

        // 2. 卖家入账 + 商品售出；任一步失败则整单回退
        try {
            Result<Void> credit = walletClient.credit(walletCommand(order.getSellerId(), order.getAmount(),
                    "INCOME", order, ":INCOME", "订单收入"));
            if (credit == null || !credit.isSuccess()) {
                throw new BizException(ResultCode.SERVICE_UNAVAILABLE, "卖家入账失败");
            }
            boolean sold = callProduct(() -> productClient.sold(order.getProductId()), "标记售出");
            if (!sold) {
                throw new BizException(ResultCode.SERVICE_UNAVAILABLE, "标记商品售出失败");
            }
        } catch (RuntimeException ex) {
            log.error("支付后续步骤失败，开始回退 orderId={}", orderId, ex);
            rollbackPaidOrder(order);
            throw new BizException(ResultCode.SYSTEM_ERROR, "支付处理失败，款项已退回，订单已取消");
        }

        // 3. PAYING → PAID；此时只有本请求持有 PAYING，正常不会失败
        int rows = orderMapper.markPaid(orderId, LocalDateTime.now());
        if (rows == 0) {
            log.error("订单不在 PAYING 状态，需人工核对 orderId={}", orderId);
            throw new BizException(ResultCode.STATE_CONFLICT, "订单状态异常，请联系管理员");
        }
        outboxWriter.writeOrderEvent("ORDER_PAID", order);
        log.info("支付成功 orderId={} amount={}", orderId, order.getAmount());
    }

    /**
     * @brief 扣款成功后的整单回退：退款 → 撤回入账 → 订单取消 → 解锁商品
     * @param order 订单
     */
    private void rollbackPaidOrder(Order order) {
        refund(order);
        if (orderMapper.markPayFailed(order.getId(), "支付处理失败，款项已退回") > 0) {
            outboxWriter.writeOrderEvent("ORDER_CANCELLED", order);
        }
        safeUnlock(order.getProductId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void ship(Long orderId) {
        Order order = requireOrder(orderId);
        Long userId = requireUserId();
        if (!order.getSellerId().equals(userId)) {
            throw new BizException(ResultCode.FORBIDDEN, "只有卖家可以发货");
        }
        int rows = orderMapper.markShipped(orderId, LocalDateTime.now());
        if (rows == 0) {
            throw new BizException(ResultCode.STATE_CONFLICT, "只有已支付订单可以发货");
        }
        outboxWriter.writeOrderEvent("ORDER_SHIPPED", order);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirm(Long orderId) {
        Order order = requireOrder(orderId);
        Long userId = requireUserId();
        if (!order.getBuyerId().equals(userId)) {
            throw new BizException(ResultCode.FORBIDDEN, "只有买家可以确认收货");
        }
        int rows = orderMapper.markCompleted(orderId, LocalDateTime.now());
        if (rows == 0) {
            throw new BizException(ResultCode.STATE_CONFLICT, "只有已发货订单可以确认收货");
        }
        outboxWriter.writeOrderEvent("ORDER_COMPLETED", order);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long orderId) {
        Order order = requireOrder(orderId);
        Long userId = requireUserId();
        if (!order.getBuyerId().equals(userId) && !isAdmin()) {
            throw new BizException(ResultCode.FORBIDDEN, "无权取消该订单");
        }
        int rows = orderMapper.markCancelled(orderId, "用户取消");
        if (rows == 0) {
            throw new BizException(ResultCode.STATE_CONFLICT, "只有待支付订单可以取消");
        }
        outboxWriter.writeOrderEvent("ORDER_CANCELLED", order);
        // 提交后再解锁：事务提交前解锁会让商品重新可购买，但取消订单还没落库
        final Long productId = order.getProductId();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                safeUnlock(productId);
            }
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelByTimeout(Long orderId) {
        Order order = orderMapper.selectById(orderId);
        // 扫描到执行之间用户可能已经付款，这里再判一次
        if (order == null || !STATUS_UNPAID.equals(order.getStatus())) {
            return;
        }
        int rows = orderMapper.markCancelled(orderId, "超时未支付，系统自动取消");
        if (rows == 0) {
            return;
        }
        outboxWriter.writeOrderEvent("ORDER_TIMEOUT", order);
        final Long productId = order.getProductId();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                safeUnlock(productId);
            }
        });
        log.info("订单超时取消 orderId={} orderNo={}", orderId, order.getOrderNo());
    }

    @Override
    public PageResult<OrderResponse> page(OrderQuery query) {
        Long userId = requireUserId();
        int pageNo = query.getPage() == null || query.getPage() < 1 ? 1 : query.getPage();
        int pageSize = query.getSize() == null || query.getSize() < 1 ? 10 : Math.min(query.getSize(), 50);

        var wrapper = Wrappers.<Order>lambdaQuery();
        if ("seller".equalsIgnoreCase(query.getRole())) {
            wrapper.eq(Order::getSellerId, userId);
        } else {
            wrapper.eq(Order::getBuyerId, userId);
        }
        if (query.getStatus() != null && !query.getStatus().isBlank()) {
            wrapper.eq(Order::getStatus, query.getStatus());
        }
        wrapper.orderByDesc(Order::getCreateTime);

        Page<Order> result = orderMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        Set<Long> reviewed = reviewedOrderIds(userId, result.getRecords());
        List<OrderResponse> records = result.getRecords().stream()
                .map(order -> toResponse(order, reviewed.contains(order.getId())))
                .toList();
        return PageResult.of(records, result.getTotal(), pageNo, pageSize);
    }

    @Override
    public OrderResponse detail(Long orderId) {
        Order order = requireOrder(orderId);
        Long userId = requireUserId();
        if (!order.getBuyerId().equals(userId) && !order.getSellerId().equals(userId) && !isAdmin()) {
            throw new BizException(ResultCode.FORBIDDEN, "无权查看该订单");
        }
        return toResponse(order, !reviewedOrderIds(userId, List.of(order)).isEmpty());
    }

    // ------------------------------------------------------------------
    // 内部工具
    // ------------------------------------------------------------------

    /**
     * @brief 查询商品快照
     * @param productId 商品 id
     * @return 快照
     */
    private ProductSnapshot loadProduct(Long productId) {
        Result<Map<String, Object>> result = productClient.brief(productId);
        if (result == null || !result.isSuccess() || result.getData() == null) {
            throw new BizException(ResultCode.NOT_FOUND, "商品不存在或已下架");
        }
        return ProductSnapshot.from(result.getData());
    }

    /**
     * @brief 查询当前用户已评价过的订单 id（一次 IN 查询，避免 N+1）
     * @param userId 当前用户
     * @param orders 订单列表
     * @return 已评价的订单 id 集合
     */
    private Set<Long> reviewedOrderIds(Long userId, List<Order> orders) {
        if (orders == null || orders.isEmpty()) {
            return Set.of();
        }
        try {
            List<Long> ids = orders.stream().map(Order::getId).toList();
            return new HashSet<>(reviewMapper.selectReviewedOrderIds(userId, ids));
        } catch (Exception ex) {
            log.warn("查询评价状态失败：{}", ex.getMessage());
            return Set.of();
        }
    }

    /**
     * @brief 退款（尽力而为）：先退买家，再撤回卖家入账
     *
     * <p>两步都用幂等键，可以安全重试。任何一步失败只记日志，
     * 不抛异常——调用方已经在处理异常路径了，这里再抛会掩盖根因。
     * 钱不对账时需要人工介入。
     *
     * @param order 订单
     */
    private void refund(Order order) {
        // 退款给买家
        try {
            Result<Void> r = walletClient.credit(walletCommand(order.getBuyerId(), order.getAmount(),
                    "REFUND", order, ":REFUND", "订单退款"));
            if (r == null || !r.isSuccess()) {
                log.error("退款失败，需人工介入 orderId={} code={}", order.getId(),
                        r == null ? null : r.getCode());
            }
        } catch (Exception ex) {
            log.error("退款异常，需人工介入 orderId={}：{}", order.getId(), ex.getMessage());
        }
        // 撤回卖家入账（幂等键 :INCOME_REVERSAL，不会重复扣）
        try {
            Result<Void> r = walletClient.deduct(walletCommand(order.getSellerId(), order.getAmount(),
                    "REFUND", order, ":INCOME_REVERSAL", "支付回退-撤回卖家入账"));
            if (r == null || !r.isSuccess()) {
                log.error("撤回卖家入账失败，需人工介入 orderId={} code={}", order.getId(),
                        r == null ? null : r.getCode());
            }
        } catch (Exception ex) {
            log.error("撤回卖家入账异常，需人工介入 orderId={}：{}", order.getId(), ex.getMessage());
        }
    }

    /**
     * @brief 调用商品服务并解析 success 标记
     * @param call 调用
     * @param action 动作名（日志用）
     * @return 是否成功
     */
    private boolean callProduct(java.util.function.Supplier<Result<Map<String, Object>>> call, String action) {
        try {
            Result<Map<String, Object>> result = call.get();
            if (result == null || !result.isSuccess() || result.getData() == null) {
                return false;
            }
            return Boolean.TRUE.equals(result.getData().get("success"));
        } catch (Exception ex) {
            log.error("调用商品服务失败 action={}：{}", action, ex.getMessage());
            return false;
        }
    }

    /**
     * @brief 解锁商品（失败不影响主流程）
     * @param productId 商品 id
     */
    private void safeUnlock(Long productId) {
        try {
            productClient.unlock(productId);
        } catch (Exception ex) {
            log.warn("解锁商品失败 productId={}：{}", productId, ex.getMessage());
        }
    }

    /**
     * @brief 构造钱包命令
     * @param userId 用户 id
     * @param amount 金额
     * @param type 流水类型
     * @param order 订单
     * @param keySuffix 幂等键后缀
     * @param remark 备注
     * @return 命令
     */
    private WalletClient.WalletOpCommand walletCommand(Long userId, BigDecimal amount, String type,
                                                       Order order, String keySuffix, String remark) {
        return WalletClient.WalletOpCommand.builder()
                .userId(userId)
                .amount(amount)
                .type(type)
                .bizType("ORDER")
                .bizId(order.getId())
                .idemKey(order.getOrderNo() + keySuffix)
                .remark(remark)
                .build();
    }

    /**
     * @brief 查询订单
     * @param orderId 订单 id
     * @return 订单
     */
    private Order requireOrder(Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BizException(ResultCode.NOT_FOUND, "订单不存在");
        }
        return order;
    }

    /**
     * @brief 组装响应
     * @param order 订单
     * @param reviewed 是否已评价
     * @return 响应
     */
    private OrderResponse toResponse(Order order, boolean reviewed) {
        Long userId = UserContext.userId();
        boolean buyer = userId != null && userId.equals(order.getBuyerId());
        boolean seller = userId != null && userId.equals(order.getSellerId());

        return OrderResponse.builder()
                .id(order.getId())
                .orderNo(order.getOrderNo())
                .productId(order.getProductId())
                .productTitle(order.getProductTitle())
                .productCover(order.getProductCover())
                .amount(order.getAmount())
                .origin(order.getOrigin())
                .originText("BARGAIN".equals(order.getOrigin()) ? "议价成交" : "直接购买")
                .offerId(order.getOfferId())
                .status(order.getStatus())
                .statusText(statusText(order.getStatus()))
                .buyerId(order.getBuyerId())
                .buyerNickname(order.getBuyerNickname())
                .sellerId(order.getSellerId())
                .sellerNickname(order.getSellerNickname())
                .createTime(order.getCreateTime())
                .payTime(order.getPayTime())
                .shipTime(order.getShipTime())
                .finishTime(order.getFinishTime())
                .cancelReason(order.getCancelReason())
                .canPay(buyer && STATUS_UNPAID.equals(order.getStatus()))
                .canShip(seller && STATUS_PAID.equals(order.getStatus()))
                .canConfirm(buyer && STATUS_SHIPPED.equals(order.getStatus()))
                .canCancel(buyer && STATUS_UNPAID.equals(order.getStatus()))
                .reviewed(reviewed)
                .build();
    }

    /**
     * @brief 状态转中文
     * @param status 状态
     * @return 中文
     */
    private String statusText(String status) {
        if (status == null) {
            return "";
        }
        return switch (status) {
            case STATUS_UNPAID -> "待支付";
            case "PAYING" -> "支付处理中";
            case STATUS_PAID -> "已支付";
            case STATUS_SHIPPED -> "已发货";
            case STATUS_COMPLETED -> "已完成";
            case "CANCELLED" -> "已取消";
            default -> status;
        };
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

    /**
     * @brief 是否管理员
     * @return 管理员返回 true
     */
    private boolean isAdmin() {
        LoginUser user = UserContext.get();
        return user != null && (user.hasRole("ADMIN") || user.hasRole("SUPER_ADMIN"));
    }
}
