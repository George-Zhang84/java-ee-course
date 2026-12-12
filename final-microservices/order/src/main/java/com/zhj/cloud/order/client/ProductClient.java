package com.zhj.cloud.order.client;

import com.zhj.cloud.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

import java.util.Map;

/**
 * @brief 商品服务 Feign 客户端
 *
 * <p><b>路径约定</b>：内部接口一律写完整路径，不要用 {@code @FeignClient(path = "/internal")}。
 * 原因见 common 的 {@code FeignIdentityInterceptor}：客户端级 path 在拦截器之后才拼接，
 * 会导致内部签名与下游校验的路径不一致（B1 踩过的坑）。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@FeignClient(name = "trade-product")
public interface ProductClient {

    /**
     * @brief 探活
     * @return 下游服务信息
     */
    @GetMapping("/internal/ping")
    Result<Map<String, Object>> ping();

    /**
     * @brief 查询商品下单所需的最小信息
     * @param id 商品 id
     * @return 商品简要信息（卖家、价格、状态等）
     */
    @GetMapping("/internal/products/{id}/brief")
    Result<Map<String, Object>> brief(@PathVariable("id") Long id);

    /**
     * @brief 锁定商品（CAS ON_SALE → LOCKED）
     * @param id 商品 id
     * @return success=true 表示锁定成功
     */
    @PostMapping("/internal/products/{id}/lock")
    Result<Map<String, Object>> lock(@PathVariable("id") Long id);

    /**
     * @brief 解锁商品（订单取消回滚）
     * @param id 商品 id
     * @return success=true 表示解锁成功
     */
    @PostMapping("/internal/products/{id}/unlock")
    Result<Map<String, Object>> unlock(@PathVariable("id") Long id);

    /**
     * @brief 标记售出（支付成功）
     * @param id 商品 id
     * @return success=true 表示成功
     */
    @PostMapping("/internal/products/{id}/sold")
    Result<Map<String, Object>> sold(@PathVariable("id") Long id);
}
