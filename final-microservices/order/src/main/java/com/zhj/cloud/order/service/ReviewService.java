package com.zhj.cloud.order.service;

import com.zhj.cloud.common.result.PageResult;
import com.zhj.cloud.order.dto.ReviewCreateRequest;
import com.zhj.cloud.order.dto.ReviewResponse;

/**
 * @brief 评价服务
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public interface ReviewService {

    /**
     * @brief 发表评价（订单完成后，买卖双方各一次）
     * @param request 评价请求
     */
    void create(ReviewCreateRequest request);

    /**
     * @brief 商品评价列表（只展示买家评价，游客可见）
     * @param productId 商品 id
     * @param page 页码
     * @param size 每页条数
     * @return 分页结果
     */
    PageResult<ReviewResponse> pageByProduct(Long productId, int page, int size);

    /**
     * @brief 我发出的评价
     * @param page 页码
     * @param size 每页条数
     * @return 分页结果
     */
    PageResult<ReviewResponse> pageMine(int page, int size);

    /**
     * @brief 我收到的评价
     * @param page 页码
     * @param size 每页条数
     * @return 分页结果
     */
    PageResult<ReviewResponse> pageReceived(int page, int size);
}
