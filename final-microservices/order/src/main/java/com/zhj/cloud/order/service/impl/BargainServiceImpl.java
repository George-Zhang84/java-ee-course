package com.zhj.cloud.order.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhj.cloud.common.exception.BizException;
import com.zhj.cloud.common.result.PageResult;
import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.common.result.ResultCode;
import com.zhj.cloud.common.security.UserContext;
import com.zhj.cloud.order.client.ProductClient;
import com.zhj.cloud.order.client.UserClient;
import com.zhj.cloud.order.dto.NotifyEvent;
import com.zhj.cloud.order.dto.OfferCreateRequest;
import com.zhj.cloud.order.dto.OfferCreateResponse;
import com.zhj.cloud.order.dto.OfferResponse;
import com.zhj.cloud.order.dto.ProductSnapshot;
import com.zhj.cloud.order.entity.BargainOffer;
import com.zhj.cloud.order.entity.Order;
import com.zhj.cloud.order.mapper.BargainOfferMapper;
import com.zhj.cloud.order.mapper.OrderMapper;
import com.zhj.cloud.order.service.BargainService;
import com.zhj.cloud.order.support.OrderFactory;
import com.zhj.cloud.order.support.OutboxWriter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * @brief 议价服务实现
 *
 * <p>{@link #settle} 是整个系统并发风险最高的一段代码，顺序不能调换：
 * <ol>
 *   <li>报价单 <b>CAS</b>：PENDING → ACCEPTED，抢不到说明已被处理/已过期；</li>
 *   <li>商品 <b>CAS</b>：ON_SALE → LOCKED，抢不到说明刚被别人买走 —— 抛异常让本地事务回滚，
 *       报价单回到 PENDING，不会出现"报价已接受但商品已卖出"的脏数据；</li>
 *   <li>本地事务写订单（{@code uk_offer} 唯一索引兜底防同一报价重复成单）并写 outbox。</li>
 * </ol>
 *
 * <p>「底价自动成交」与「卖家手动接受」共用 {@link #settle}，
 * 区别只在操作者与通知文案——两条路径的原子性保证完全一致。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BargainServiceImpl implements BargainService {

    private static final String PENDING = "PENDING";
    private static final String ACCEPTED = "ACCEPTED";
    private static final String REJECTED = "REJECTED";
    private static final String CANCELLED = "CANCELLED";
    private static final String EXPIRED = "EXPIRED";

    private final BargainOfferMapper offerMapper;

    private final OrderMapper orderMapper;

    private final ProductClient productClient;

    private final UserClient userClient;

    private final OrderFactory orderFactory;

    private final OutboxWriter outboxWriter;

    /** @brief 同一买家对同一商品的最大出价次数 */
    @Value("${trade.offer.max-attempts:3}")
    private int maxAttempts;

    /** @brief 报价单有效期（小时） */
    @Value("${trade.offer.expire-hours:24}")
    private int expireHours;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OfferCreateResponse createOffer(OfferCreateRequest request) {
        Long buyerId = requireUserId();
        ProductSnapshot product = loadProduct(request.getProductId());

        if (product.sellerId().equals(buyerId)) {
            throw new BizException(ResultCode.BUSINESS_ERROR, "不能对自己的商品出价");
        }
        if (!product.onSale()) {
            throw new BizException(ResultCode.STATE_CONFLICT, "商品已下架或已被他人购买");
        }
        if (!product.bargainable()) {
            throw new BizException(ResultCode.BUSINESS_ERROR, "该商品不支持议价");
        }
        if (request.getOfferPrice().compareTo(product.price()) >= 0) {
            throw new BizException(ResultCode.BUSINESS_ERROR, "出价必须低于售价 " + product.price() + " 元");
        }
        if (offerMapper.countPending(product.id(), buyerId) > 0) {
            throw new BizException(ResultCode.BUSINESS_ERROR, "你对该商品还有一条待处理的报价，请等待卖家回复");
        }
        if (offerMapper.countTotal(product.id(), buyerId) >= maxAttempts) {
            throw new BizException(ResultCode.BUSINESS_ERROR, "对同一商品最多出价 " + maxAttempts + " 次");
        }

        BargainOffer offer = new BargainOffer();
        offer.setProductId(product.id());
        offer.setBuyerId(buyerId);
        offer.setSellerId(product.sellerId());
        offer.setOfferPrice(request.getOfferPrice());
        offer.setMessage(request.getMessage());
        offer.setStatus(PENDING);
        // 显式写时间，不依赖数据库默认值（时区不一致时过期判断会整体偏移）
        LocalDateTime now = LocalDateTime.now();
        offer.setCreateTime(now);
        offer.setExpireTime(now.plusHours(expireHours));
        offerMapper.insert(offer);

        // 达到卖家底价 -> 自动成交；底价为空则只能等卖家人工确认
        if (product.minPrice() != null && request.getOfferPrice().compareTo(product.minPrice()) >= 0) {
            Long orderId = settle(offer, product, "OFFER_AUTO_ACCEPTED");
            log.info("议价自动成交 offerId={} orderId={} price={}", offer.getId(), orderId, request.getOfferPrice());
            return OfferCreateResponse.builder()
                    .offerId(offer.getId())
                    .autoAccepted(true)
                    .orderId(orderId)
                    .message("出价已达到卖家底价，已自动成交，请尽快支付")
                    .build();
        }

        outboxWriter.writeBargainEvent("OFFER_CREATED", offer, product.title(), null);
        log.info("议价创建 offerId={} productId={} buyerId={} price={}",
                offer.getId(), product.id(), buyerId, request.getOfferPrice());
        return OfferCreateResponse.builder()
                .offerId(offer.getId())
                .autoAccepted(false)
                .message("报价已发送，等待卖家回复")
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long accept(Long offerId) {
        BargainOffer offer = requireOffer(offerId);
        Long userId = requireUserId();
        if (!offer.getSellerId().equals(userId)) {
            throw new BizException(ResultCode.NOT_OWNER, "只有卖家可以处理该报价");
        }
        if (!PENDING.equals(offer.getStatus())) {
            throw new BizException(ResultCode.STATE_CONFLICT, "该报价已被处理或已过期");
        }
        ProductSnapshot product = loadProduct(offer.getProductId());
        if (!product.onSale()) {
            throw new BizException(ResultCode.STATE_CONFLICT, "商品已下架或已被他人购买，无法接受该报价");
        }
        Long orderId = settle(offer, product, "OFFER_ACCEPTED");
        log.info("议价成交 offerId={} orderId={} amount={}", offerId, orderId, offer.getOfferPrice());
        return orderId;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reject(Long offerId) {
        BargainOffer offer = requireOffer(offerId);
        Long userId = requireUserId();
        if (!offer.getSellerId().equals(userId)) {
            throw new BizException(ResultCode.NOT_OWNER, "只有卖家可以处理该报价");
        }
        int rows = offerMapper.markHandled(offerId, REJECTED, LocalDateTime.now());
        if (rows == 0) {
            throw new BizException(ResultCode.STATE_CONFLICT, "该报价已被处理或已过期");
        }
        outboxWriter.writeBargainEvent("OFFER_REJECTED", offer, productTitle(offer.getProductId()), null);
        log.info("议价拒绝 offerId={} sellerId={}", offerId, userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long offerId) {
        BargainOffer offer = requireOffer(offerId);
        Long userId = requireUserId();
        if (!offer.getBuyerId().equals(userId)) {
            throw new BizException(ResultCode.NOT_OWNER, "只能撤回自己发出的报价");
        }
        int rows = offerMapper.markHandled(offerId, CANCELLED, LocalDateTime.now());
        if (rows == 0) {
            throw new BizException(ResultCode.STATE_CONFLICT, "该报价已被处理或已过期");
        }
        log.info("议价撤回 offerId={} buyerId={}", offerId, userId);
    }

    @Override
    public PageResult<OfferResponse> pageSent(int page, int size) {
        Long buyerId = requireUserId();
        return pageBy(Wrappers.<BargainOffer>lambdaQuery().eq(BargainOffer::getBuyerId, buyerId), page, size);
    }

    @Override
    public PageResult<OfferResponse> pageReceived(int page, int size) {
        Long sellerId = requireUserId();
        return pageBy(Wrappers.<BargainOffer>lambdaQuery().eq(BargainOffer::getSellerId, sellerId), page, size);
    }

    @Override
    public int expireDueOffers(int limit) {
        List<BargainOffer> expired = offerMapper.selectExpired(LocalDateTime.now(), limit);
        int count = 0;
        for (BargainOffer offer : expired) {
            try {
                if (offerMapper.markHandled(offer.getId(), EXPIRED, LocalDateTime.now()) == 0) {
                    continue;
                }
                // 过期只是状态流转，不需要事务补偿；通知走 outbox 保证不丢
                outboxWriter.writeBargainEvent("OFFER_EXPIRED", offer, productTitle(offer.getProductId()), null);
                count++;
            } catch (Exception ex) {
                log.warn("报价单过期处理失败 offerId={}：{}", offer.getId(), ex.getMessage());
            }
        }
        if (count > 0) {
            log.info("过期报价单处理完成 count={}", count);
        }
        return count;
    }

    // ------------------------------------------------------------------
    // 内部方法
    // ------------------------------------------------------------------

    /**
     * @brief 成交核心：报价单 CAS → 商品 CAS → 写订单 + outbox
     *
     * <p>三步里任何一步失败都会抛异常，由 {@code @Transactional} 回滚本地状态；
     * 已经远程锁定的商品则用 {@code unlock} 补偿回去。
     *
     * @param offer 报价单
     * @param product 商品快照
     * @param acceptedEvent 成交事件类型（人工接受 / 底价自动成交）
     * @return 订单 id
     */
    private Long settle(BargainOffer offer, ProductSnapshot product, String acceptedEvent) {
        int handled = offerMapper.markAccepted(offer.getId(), LocalDateTime.now());
        if (handled == 0) {
            throw new BizException(ResultCode.STATE_CONFLICT, "报价状态已变更，请刷新后重试");
        }
        boolean locked = callProduct(() -> productClient.lock(product.id()), "锁定商品");
        if (!locked) {
            throw new BizException(ResultCode.STATE_CONFLICT, "商品刚被其他人买走，报价无法成交");
        }
        try {
            Order order = orderFactory.bargain(product, offer.getBuyerId(), offer.getOfferPrice(), offer.getId());
            orderMapper.insert(order);
            outboxWriter.writeBargainEvent(acceptedEvent, offer, product.title(), order.getId());
            return order.getId();
        } catch (RuntimeException ex) {
            // 订单没落库就把商品放回去，否则商品会永久卡在 LOCKED
            safeUnlock(product.id());
            throw ex;
        }
    }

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
     * @brief 查询商品标题（失败降级为 null，只影响文案不影响主流程）
     * @param productId 商品 id
     * @return 标题或 null
     */
    private String productTitle(Long productId) {
        try {
            Result<Map<String, Object>> result = productClient.brief(productId);
            if (result != null && result.isSuccess() && result.getData() != null) {
                return (String) result.getData().get("title");
            }
        } catch (Exception ex) {
            log.warn("查询商品标题失败 productId={}：{}", productId, ex.getMessage());
        }
        return null;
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
     * @brief 解锁商品（失败只记日志）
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
     * @brief 报价单分页并补齐商品与用户信息
     * @param wrapper 查询条件
     * @param page 页码
     * @param size 每页条数
     * @return 分页结果
     */
    private PageResult<OfferResponse> pageBy(
            com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<BargainOffer> wrapper,
            int page, int size) {
        wrapper.orderByDesc(BargainOffer::getCreateTime);
        int pageNo = Math.max(page, 1);
        int pageSize = Math.min(Math.max(size, 1), 50);
        Page<BargainOffer> result = offerMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        List<BargainOffer> records = result.getRecords();
        if (records.isEmpty()) {
            return PageResult.empty(result.getCurrent(), result.getSize());
        }

        Map<Long, ProductSnapshot> products = batchProducts(records.stream()
                .map(BargainOffer::getProductId).toList());
        Map<Long, UserClient.UserBrief> users = batchUsers(records.stream()
                .flatMap(o -> java.util.stream.Stream.of(o.getBuyerId(), o.getSellerId()))
                .toList());
        Long currentUserId = UserContext.userId();

        List<OfferResponse> list = records.stream()
                .map(offer -> toResponse(offer, products.get(offer.getProductId()), users, currentUserId))
                .toList();
        return PageResult.of(list, result.getTotal(), result.getCurrent(), result.getSize());
    }

    /**
     * @brief 组装单条报价响应
     * @param offer 报价单
     * @param product 商品快照
     * @param users 用户简要信息表（昵称、信用分）
     * @param currentUserId 当前用户
     * @return 响应
     */
    private OfferResponse toResponse(BargainOffer offer, ProductSnapshot product,
                                     Map<Long, UserClient.UserBrief> users, Long currentUserId) {
        boolean pending = PENDING.equals(offer.getStatus());
        UserClient.UserBrief buyer = users.get(offer.getBuyerId());
        UserClient.UserBrief seller = users.get(offer.getSellerId());
        return OfferResponse.builder()
                .id(offer.getId())
                .productId(offer.getProductId())
                .productTitle(product == null ? null : product.title())
                .productCover(product == null ? null : product.coverUrl())
                .productPrice(product == null ? null : product.price())
                .offerPrice(offer.getOfferPrice())
                .message(offer.getMessage())
                .status(offer.getStatus())
                .statusText(statusText(offer.getStatus()))
                .buyerId(offer.getBuyerId())
                .buyerNickname(buyer == null ? null : buyer.getNickname())
                .buyerCreditScore(buyer == null ? null : buyer.getCreditScore())
                .sellerId(offer.getSellerId())
                .sellerNickname(seller == null ? null : seller.getNickname())
                .expireTime(offer.getExpireTime())
                .handledTime(offer.getHandledTime())
                .createTime(offer.getCreateTime())
                .canHandle(pending && offer.getSellerId().equals(currentUserId))
                .canCancel(pending && offer.getBuyerId().equals(currentUserId))
                .build();
    }

    /**
     * @brief 批量查询商品快照（去重后逐个取，页大小 ≤50 可控）
     * @param productIds 商品 id
     * @return 商品 id → 快照
     */
    private Map<Long, ProductSnapshot> batchProducts(Collection<Long> productIds) {
        return productIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .flatMap(id -> {
                    try {
                        Result<Map<String, Object>> result = productClient.brief(id);
                        if (result != null && result.isSuccess() && result.getData() != null) {
                            return java.util.stream.Stream.of(ProductSnapshot.from(result.getData()));
                        }
                    } catch (Exception ex) {
                        log.warn("批量查询商品失败 productId={}：{}", id, ex.getMessage());
                    }
                    return java.util.stream.Stream.empty();
                })
                .collect(Collectors.toMap(ProductSnapshot::id, snapshot -> snapshot, (a, b) -> a));
    }

    /**
     * @brief 批量查询用户简要信息（昵称、信用分），失败降级为空表
     * @param userIds 用户 id
     * @return 用户 id → 简要信息
     */
    private Map<Long, UserClient.UserBrief> batchUsers(Collection<Long> userIds) {
        List<Long> distinct = userIds.stream().filter(Objects::nonNull).distinct().toList();
        if (distinct.isEmpty()) {
            return Map.of();
        }
        try {
            Result<List<UserClient.UserBrief>> result = userClient.batch(
                    distinct.stream().map(String::valueOf).collect(Collectors.joining(",")));
            if (result != null && result.isSuccess() && result.getData() != null) {
                return result.getData().stream()
                        .collect(Collectors.toMap(UserClient.UserBrief::getId, brief -> brief, (a, b) -> a));
            }
        } catch (Exception ex) {
            log.warn("批量查询用户信息失败：{}", ex.getMessage());
        }
        return Map.of();
    }

    /**
     * @brief 查询报价单
     * @param offerId 报价单 id
     * @return 报价单
     */
    private BargainOffer requireOffer(Long offerId) {
        BargainOffer offer = offerId == null ? null : offerMapper.selectById(offerId);
        if (offer == null) {
            throw new BizException(ResultCode.NOT_FOUND, "报价单不存在");
        }
        return offer;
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
            case PENDING -> "待处理";
            case ACCEPTED -> "已接受";
            case REJECTED -> "已拒绝";
            case CANCELLED -> "已撤回";
            case EXPIRED -> "已过期";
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
}
