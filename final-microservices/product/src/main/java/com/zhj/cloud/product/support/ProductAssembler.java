package com.zhj.cloud.product.support;

import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.product.client.UserClient;
import com.zhj.cloud.product.dto.ProductListResponse;
import com.zhj.cloud.product.dto.UserBrief;
import com.zhj.cloud.product.entity.Category;
import com.zhj.cloud.product.entity.Product;
import com.zhj.cloud.product.mapper.CategoryMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * @brief 商品响应组装器
 *
 * 列表页要展示"分类名"和"卖家昵称"，前者在 product_db、后者在 user_db。
 * 这里统一做批量补齐：一次 {@code selectBatchIds} + 一次 Feign 批量查询，
 * 避免逐条 N+1。用户服务不可用时昵称降级为空，不影响商品本身展示。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProductAssembler {

    private final CategoryMapper categoryMapper;

    private final UserClient userClient;

    /**
     * @brief 组装商品列表项
     * @param products 商品实体列表
     * @return 响应列表
     */
    public List<ProductListResponse> toListResponses(List<Product> products) {
        if (products == null || products.isEmpty()) {
            return List.of();
        }
        Map<Long, String> categoryNames = loadCategoryNames(
                products.stream().map(Product::getCategoryId).collect(Collectors.toSet()));
        Map<Long, UserBrief> sellers = loadUsers(
                products.stream().map(Product::getSellerId).collect(Collectors.toSet()));

        return products.stream().map(product -> {
            UserBrief seller = sellers.get(product.getSellerId());
            return ProductListResponse.builder()
                    .id(product.getId())
                    .title(product.getTitle())
                    .price(product.getPrice())
                    .coverUrl(product.getCoverUrl())
                    .conditionLevel(product.getConditionLevel())
                    .location(product.getLocation())
                    .categoryId(product.getCategoryId())
                    .categoryName(categoryNames.get(product.getCategoryId()))
                    .sellerId(product.getSellerId())
                    .sellerNickname(seller == null ? null : seller.getNickname())
                    .allowBargain(product.getAllowBargain())
                    .status(product.getStatus())
                    .statusText(statusText(product.getStatus()))
                    .views(product.getViews())
                    .createTime(product.getCreateTime())
                    .build();
        }).toList();
    }

    /**
     * @brief 批量查询分类名
     * @param ids 分类 id 集合
     * @return id → 名称
     */
    private Map<Long, String> loadCategoryNames(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Map.of();
        }
        return categoryMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Category::getId, Category::getName, (a, b) -> a));
    }

    /**
     * @brief 批量查询卖家简要信息（失败降级为空）
     * @param ids 用户 id 集合
     * @return id → 用户
     */
    private Map<Long, UserBrief> loadUsers(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Map.of();
        }
        try {
            String joined = ids.stream().map(String::valueOf).collect(Collectors.joining(","));
            Result<List<UserBrief>> result = userClient.batch(joined);
            if (result != null && result.isSuccess() && result.getData() != null) {
                return result.getData().stream()
                        .collect(Collectors.toMap(UserBrief::getId, user -> user, (a, b) -> a));
            }
        } catch (Exception ex) {
            log.warn("查询用户信息失败，昵称降级为空：{}", ex.getMessage());
        }
        return Map.of();
    }

    /**
     * @brief 商品状态转中文
     * @param status 状态码
     * @return 中文描述
     */
    public static String statusText(String status) {
        if (status == null) {
            return "";
        }
        return switch (status) {
            case "PENDING" -> "待审核";
            case "ON_SALE" -> "在售";
            case "LOCKED" -> "交易中";
            case "SOLD" -> "已售出";
            case "REJECTED" -> "已驳回";
            case "OFF_SHELF" -> "已下架";
            default -> status;
        };
    }

    /**
     * @brief 查询单个用户
     * @param userId 用户 id
     * @return 用户简要信息，失败返回 null
     */
    public UserBrief loadUser(Long userId) {
        if (userId == null) {
            return null;
        }
        Set<Long> ids = Set.of(userId);
        return loadUsers(ids).get(userId);
    }
}
