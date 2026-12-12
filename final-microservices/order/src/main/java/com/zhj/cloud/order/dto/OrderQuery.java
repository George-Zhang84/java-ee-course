package com.zhj.cloud.order.dto;

import lombok.Data;

/**
 * @brief 订单查询条件
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
public class OrderQuery {

    /** @brief buyer 我买到的 / seller 我卖出的 */
    private String role;

    /** @brief 状态筛选 */
    private String status;

    private Integer page = 1;

    private Integer size = 10;
}
