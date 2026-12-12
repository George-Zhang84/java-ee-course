package com.zhj.cloud.order.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhj.cloud.common.exception.BizException;
import com.zhj.cloud.common.result.PageResult;
import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.common.result.ResultCode;
import com.zhj.cloud.common.security.UserContext;
import com.zhj.cloud.order.client.UserClient;
import com.zhj.cloud.order.dto.ReviewCreateRequest;
import com.zhj.cloud.order.dto.ReviewResponse;
import com.zhj.cloud.order.entity.Order;
import com.zhj.cloud.order.entity.Review;
import com.zhj.cloud.order.mapper.OrderMapper;
import com.zhj.cloud.order.mapper.ReviewMapper;
import com.zhj.cloud.order.service.ReviewService;
import com.zhj.cloud.order.support.OutboxWriter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * @brief 评价服务实现
 *
 * <p>信用分规则（简单、可解释）：4~5 星 +1，3 星不变，1~2 星 -2，由 user 服务限制在 0~150。
 * 信用分调整是"尽力而为"的远程调用：失败只记日志，不影响评价本身落库——
 * 评价是用户表达，不该因为另一个服务抖动而丢失；分数少加一次可以在对账里补。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReviewServiceImpl implements ReviewService {

    private static final String STATUS_COMPLETED = "COMPLETED";

    private final ReviewMapper reviewMapper;

    private final OrderMapper orderMapper;

    private final UserClient userClient;

    private final OutboxWriter outboxWriter;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(ReviewCreateRequest request) {
        Long currentUserId = requireUserId();
        Order order = orderMapper.selectById(request.getOrderId());
        if (order == null) {
            throw new BizException(ResultCode.NOT_FOUND, "订单不存在");
        }
        boolean isBuyer = order.getBuyerId().equals(currentUserId);
        boolean isSeller = order.getSellerId().equals(currentUserId);
        if (!isBuyer && !isSeller) {
            throw new BizException(ResultCode.NOT_OWNER, "只有订单参与方可以评价");
        }
        if (!STATUS_COMPLETED.equals(order.getStatus())) {
            throw new BizException(ResultCode.STATE_CONFLICT, "订单完成后才能评价");
        }

        Review review = new Review();
        review.setOrderId(order.getId());
        review.setProductId(order.getProductId());
        review.setReviewerId(currentUserId);
        review.setRevieweeId(isBuyer ? order.getSellerId() : order.getBuyerId());
        review.setReviewerRole(isBuyer ? "BUYER" : "SELLER");
        review.setScore(request.getScore());
        review.setContent(request.getContent());
        review.setCreateTime(LocalDateTime.now());
        try {
            reviewMapper.insert(review);
        } catch (DuplicateKeyException ex) {
            // 并发重复提交由 uk_order_reviewer 兜底
            throw new BizException(ResultCode.BUSINESS_ERROR, "你已经评价过该订单了");
        }

        adjustCredit(review.getRevieweeId(), creditDelta(request.getScore()));
        outboxWriter.writeReviewEvent(order, review.getRevieweeId(), request.getScore());
        log.info("评价成功 orderId={} reviewer={} score={}", order.getId(), currentUserId, request.getScore());
    }

    @Override
    public PageResult<ReviewResponse> pageByProduct(Long productId, int page, int size) {
        return toPage(reviewMapper.selectPage(pageArgs(page, size),
                Wrappers.<Review>lambdaQuery()
                        .eq(Review::getProductId, productId)
                        .eq(Review::getReviewerRole, "BUYER")
                        .orderByDesc(Review::getCreateTime)));
    }

    @Override
    public PageResult<ReviewResponse> pageMine(int page, int size) {
        Long userId = requireUserId();
        return toPage(reviewMapper.selectPage(pageArgs(page, size),
                Wrappers.<Review>lambdaQuery()
                        .eq(Review::getReviewerId, userId)
                        .orderByDesc(Review::getCreateTime)));
    }

    @Override
    public PageResult<ReviewResponse> pageReceived(int page, int size) {
        Long userId = requireUserId();
        return toPage(reviewMapper.selectPage(pageArgs(page, size),
                Wrappers.<Review>lambdaQuery()
                        .eq(Review::getRevieweeId, userId)
                        .orderByDesc(Review::getCreateTime)));
    }

    // ------------------------------------------------------------------
    // 内部方法
    // ------------------------------------------------------------------

    /**
     * @brief 分页参数收敛（页码 ≥1，每页 1~50）
     * @param page 页码
     * @param size 每页条数
     * @return Page
     */
    private Page<Review> pageArgs(int page, int size) {
        return new Page<>(Math.max(page, 1), Math.min(Math.max(size, 1), 50));
    }

    /**
     * @brief 分页结果装配（补评价人昵称）
     * @param result 分页结果
     * @return 分页响应
     */
    private PageResult<ReviewResponse> toPage(Page<Review> result) {
        List<Review> records = result.getRecords();
        if (records.isEmpty()) {
            return PageResult.empty(result.getCurrent(), result.getSize());
        }
        Map<Long, String> nicknames = batchNicknames(records.stream().map(Review::getReviewerId).toList());
        List<ReviewResponse> list = records.stream()
                .map(review -> ReviewResponse.builder()
                        .id(review.getId())
                        .orderId(review.getOrderId())
                        .productId(review.getProductId())
                        .score(review.getScore())
                        .content(review.getContent())
                        .reviewerRole(review.getReviewerRole())
                        .reviewerId(review.getReviewerId())
                        .reviewerNickname(nicknames.get(review.getReviewerId()))
                        .revieweeId(review.getRevieweeId())
                        .createTime(review.getCreateTime())
                        .build())
                .toList();
        return PageResult.of(list, result.getTotal(), result.getCurrent(), result.getSize());
    }

    /**
     * @brief 批量查询昵称（失败降级为空表）
     * @param userIds 用户 id
     * @return 用户 id → 昵称
     */
    private Map<Long, String> batchNicknames(Collection<Long> userIds) {
        List<Long> distinct = userIds.stream().filter(Objects::nonNull).distinct().toList();
        if (distinct.isEmpty()) {
            return Map.of();
        }
        try {
            Result<List<UserClient.UserBrief>> result = userClient.batch(
                    distinct.stream().map(String::valueOf).collect(Collectors.joining(",")));
            if (result != null && result.isSuccess() && result.getData() != null) {
                return result.getData().stream()
                        .collect(Collectors.toMap(UserClient.UserBrief::getId,
                                brief -> brief.getNickname() == null ? "" : brief.getNickname(), (a, b) -> a));
            }
        } catch (Exception ex) {
            log.warn("查询评价人昵称失败：{}", ex.getMessage());
        }
        return Map.of();
    }

    /**
     * @brief 信用分增量
     * @param score 评分
     * @return +1 / 0 / -2
     */
    private int creditDelta(int score) {
        if (score >= 4) {
            return 1;
        }
        return score <= 2 ? -2 : 0;
    }

    /**
     * @brief 调整被评价人信用分（尽力而为）
     * @param userId 用户 id
     * @param delta 增量
     */
    private void adjustCredit(Long userId, int delta) {
        if (delta == 0) {
            return;
        }
        try {
            userClient.adjustCredit(userId, new UserClient.CreditCommand(delta));
        } catch (Exception ex) {
            log.warn("调整信用分失败 userId={} delta={}：{}", userId, delta, ex.getMessage());
        }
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
