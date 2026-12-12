package com.zhj.cloud.order.dto;

import java.math.BigDecimal;
import java.util.Map;

/**
 * @brief 商品快照（下单与议价共用）
 *
 * <p>由 product 服务的内部接口 {@code GET /internal/products/{id}/brief} 返回的 Map 转换而来。
 * 独立成 record 而不是继续在各处解析 Map，是为了把"下单到底依赖商品哪些字段"这件事
 * 收敛到一个地方：新增字段只改这里，编译期就能发现漏改。
 *
 * <p>字段语义与 product 服务保持一致：
 * <ul>
 *   <li>{@code status}：ON_SALE 可交易 / LOCKED 已被他人下单 / SOLD 已售出 / 其他不可交易；</li>
 *   <li>{@code minPrice}：卖家底价，出价达到即自动成交（为空表示只能人工接受）；</li>
 *   <li>{@code allowBargain}：1 表示允许议价。</li>
 * </ul>
 *
 * @param id           商品 id
 * @param sellerId     卖家 id
 * @param title        标题（订单快照）
 * @param coverUrl     封面（订单快照）
 * @param price        挂牌价
 * @param minPrice     底价，可为 null
 * @param status       商品状态
 * @param allowBargain 是否允许议价
 * @author 张豪杰
 * @date 2026-12-12
 */
public record ProductSnapshot(Long id, Long sellerId, String title, String coverUrl,
                              BigDecimal price, BigDecimal minPrice, String status,
                              boolean allowBargain) {

    /**
     * @brief 由远程 Map 构造快照
     *
     * <p>远程返回的是 JSON 反序列化后的 Map，数字可能是 Integer/Long/BigDecimal/String，
     * 统一走字符串中转，避免 {@code ClassCastException}。
     *
     * @param data 远程数据
     * @return 快照
     */
    public static ProductSnapshot from(Map<String, Object> data) {
        return new ProductSnapshot(
                toLong(data.get("id")),
                toLong(data.get("sellerId")),
                (String) data.get("title"),
                (String) data.get("coverUrl"),
                toDecimal(data.get("price")),
                toDecimal(data.get("minPrice")),
                (String) data.get("status"),
                toInt(data.get("allowBargain")) == 1);
    }

    /**
     * @brief 是否在售（唯一可交易状态）
     * @return 在售返回 true
     */
    public boolean onSale() {
        return "ON_SALE".equals(status);
    }

    /**
     * @brief 是否可议价
     * @return 在售且允许议价返回 true
     */
    public boolean bargainable() {
        return onSale() && allowBargain;
    }

    /**
     * @brief 安全转 Long
     * @param value 原值
     * @return Long，null 原样返回
     */
    private static Long toLong(Object value) {
        return value == null ? null : Long.valueOf(String.valueOf(value));
    }

    /**
     * @brief 安全转 Integer
     * @param value 原值
     * @return int，null 视为 0
     */
    private static int toInt(Object value) {
        return value == null ? 0 : Integer.parseInt(String.valueOf(value));
    }

    /**
     * @brief 安全转 BigDecimal
     * @param value 原值
     * @return BigDecimal，null 转换为 null（底价允许为空）
     */
    private static BigDecimal toDecimal(Object value) {
        return value == null ? null : new BigDecimal(String.valueOf(value));
    }
}
