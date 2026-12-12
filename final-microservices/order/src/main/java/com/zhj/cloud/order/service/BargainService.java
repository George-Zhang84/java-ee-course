package com.zhj.cloud.order.service;

import com.zhj.cloud.common.result.PageResult;
import com.zhj.cloud.order.dto.OfferCreateRequest;
import com.zhj.cloud.order.dto.OfferCreateResponse;
import com.zhj.cloud.order.dto.OfferResponse;

/**
 * @brief 议价服务
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public interface BargainService {

    /**
     * @brief 买家出价（达到卖家底价时自动成交并生成订单）
     * @param request 出价请求
     * @return 结果（含是否自动成交）
     */
    OfferCreateResponse createOffer(OfferCreateRequest request);

    /**
     * @brief 卖家接受报价（锁商品 + 生成订单），返回订单 id
     * @param offerId 报价单 id
     * @return 订单 id
     */
    Long accept(Long offerId);

    /**
     * @brief 卖家拒绝报价
     * @param offerId 报价单 id
     */
    void reject(Long offerId);

    /**
     * @brief 买家撤回报价
     * @param offerId 报价单 id
     */
    void cancel(Long offerId);

    /**
     * @brief 我发出的报价
     * @param page 页码
     * @param size 每页条数
     * @return 分页结果
     */
    PageResult<OfferResponse> pageSent(int page, int size);

    /**
     * @brief 我收到的报价
     * @param page 页码
     * @param size 每页条数
     * @return 分页结果
     */
    PageResult<OfferResponse> pageReceived(int page, int size);

    /**
     * @brief 处理已过期的报价单（定时任务调用）
     * @param limit 单批上限
     * @return 本次处理条数
     */
    int expireDueOffers(int limit);
}
