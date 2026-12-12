package com.zhj.cloud.product.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.zhj.cloud.common.exception.BizException;
import com.zhj.cloud.common.result.ResultCode;
import com.zhj.cloud.common.security.UserContext;
import com.zhj.cloud.product.dto.ProductListResponse;
import com.zhj.cloud.product.entity.Favorite;
import com.zhj.cloud.product.entity.Product;
import com.zhj.cloud.product.mapper.FavoriteMapper;
import com.zhj.cloud.product.mapper.ProductMapper;
import com.zhj.cloud.product.service.FavoriteService;
import com.zhj.cloud.product.support.ProductAssembler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * @brief 收藏服务实现
 *
 * 幂等靠两层：先查一次（覆盖绝大多数重复点击），再靠唯一索引
 * {@code uk_user_product} 兜住并发插入（捕获 DuplicateKeyException 视为成功）。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FavoriteServiceImpl implements FavoriteService {

    private final FavoriteMapper favoriteMapper;
    private final ProductMapper productMapper;
    private final ProductAssembler assembler;

    @Override
    public List<ProductListResponse> listMine() {
        Long userId = requireUserId();
        List<Favorite> favorites = favoriteMapper.selectList(Wrappers.<Favorite>lambdaQuery()
                .eq(Favorite::getUserId, userId)
                .orderByDesc(Favorite::getCreateTime));
        if (favorites.isEmpty()) {
            return List.of();
        }
        List<Long> productIds = favorites.stream().map(Favorite::getProductId).toList();
        List<Product> products = productMapper.selectBatchIds(productIds);
        return assembler.toListResponses(products);
    }

    @Override
    public void add(Long productId) {
        Long userId = requireUserId();
        Product product = productMapper.selectById(productId);
        if (product == null || !"ON_SALE".equals(product.getStatus())) {
            throw new BizException(ResultCode.NOT_FOUND, "商品不存在或已下架");
        }
        Long exists = favoriteMapper.selectCount(Wrappers.<Favorite>lambdaQuery()
                .eq(Favorite::getUserId, userId)
                .eq(Favorite::getProductId, productId));
        if (exists != null && exists > 0) {
            return;
        }
        Favorite favorite = new Favorite();
        favorite.setUserId(userId);
        favorite.setProductId(productId);
        try {
            favoriteMapper.insert(favorite);
        } catch (DuplicateKeyException ex) {
            // 并发重复收藏：唯一索引已保证只有一条，视为成功
            log.debug("重复收藏 userId={} productId={}", userId, productId);
        }
    }

    @Override
    public void remove(Long productId) {
        Long userId = requireUserId();
        favoriteMapper.delete(Wrappers.<Favorite>lambdaQuery()
                .eq(Favorite::getUserId, userId)
                .eq(Favorite::getProductId, productId));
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
