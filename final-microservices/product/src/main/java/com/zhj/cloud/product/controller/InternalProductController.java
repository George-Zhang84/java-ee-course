package com.zhj.cloud.product.controller;

import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.product.dto.ProductBrief;
import com.zhj.cloud.product.service.ProductService;
import com.zhj.cloud.product.service.impl.ProductBriefReader;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * @brief 内部商品接口（供 order 服务编排下单/支付/取消）
 *
 * 这些接口只能通过服务间调用访问：网关不转发 {@code /internal/**}，
 * 且无内部签名的直连请求会被过滤器拒绝。
 *
 * <p>三者的语义都是"条件更新"：
 * <ul>
 *   <li>{@code lock}：ON_SALE → LOCKED，失败说明被别人抢先下单；</li>
 *   <li>{@code unlock}：LOCKED → ON_SALE，订单取消时回滚；</li>
 *   <li>{@code sold}：LOCKED → SOLD，支付成功后置终态。</li>
 * </ul>
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@RestController
@RequestMapping("/internal/products")
@RequiredArgsConstructor
public class InternalProductController {

    private final ProductService productService;

    private final ProductBriefReader briefReader;

    /**
     * @brief 查询下单所需的最小信息
     * @param id 商品 id
     * @return 商品简要信息
     */
    @GetMapping("/{id}/brief")
    public Result<ProductBrief> brief(@PathVariable Long id) {
        return Result.ok(briefReader.read(id));
    }

    /**
     * @brief 锁定商品
     * @param id 商品 id
     * @return 是否成功
     */
    @PostMapping("/{id}/lock")
    public Result<Map<String, Object>> lock(@PathVariable Long id) {
        boolean success = productService.lock(id);
        return Result.ok(body(id, success));
    }

    /**
     * @brief 解锁商品
     * @param id 商品 id
     * @return 是否成功
     */
    @PostMapping("/{id}/unlock")
    public Result<Map<String, Object>> unlock(@PathVariable Long id) {
        boolean success = productService.unlock(id);
        return Result.ok(body(id, success));
    }

    /**
     * @brief 标记售出
     * @param id 商品 id
     * @return 是否成功
     */
    @PostMapping("/{id}/sold")
    public Result<Map<String, Object>> sold(@PathVariable Long id) {
        boolean success = productService.markSold(id);
        return Result.ok(body(id, success));
    }

    /**
     * @brief 构造响应体
     * @param id 商品 id
     * @param success 是否成功
     * @return 响应数据
     */
    private Map<String, Object> body(Long id, boolean success) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("productId", id);
        body.put("success", success);
        return body;
    }
}
