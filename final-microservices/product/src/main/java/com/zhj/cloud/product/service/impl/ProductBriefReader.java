package com.zhj.cloud.product.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.zhj.cloud.common.exception.BizException;
import com.zhj.cloud.common.result.ResultCode;
import com.zhj.cloud.product.dto.ProductBrief;
import com.zhj.cloud.product.entity.Product;
import com.zhj.cloud.product.mapper.ProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * @brief 商品简要信息查询（供内部接口使用）
 *
 * 单独抽出而不是塞进 ProductServiceImpl，是为了让"下单需要的字段"与"前端展示字段"解耦：
 * 下单只要价格、卖家、状态，不需要浏览权限、脱敏、计数等逻辑。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Component
@RequiredArgsConstructor
public class ProductBriefReader {

    private final ProductMapper productMapper;

    /**
     * @brief 查询商品简要信息
     * @param id 商品 id
     * @return 简要信息
     */
    public ProductBrief read(Long id) {
        Product product = productMapper.selectById(id);
        if (product == null) {
            throw new BizException(ResultCode.NOT_FOUND, "商品不存在");
        }
        return ProductBrief.builder()
                .id(product.getId())
                .sellerId(product.getSellerId())
                .title(product.getTitle())
                .coverUrl(product.getCoverUrl())
                .price(product.getPrice())
                .minPrice(product.getMinPrice())
                .status(product.getStatus())
                .allowBargain(product.getAllowBargain())
                .build();
    }
}
