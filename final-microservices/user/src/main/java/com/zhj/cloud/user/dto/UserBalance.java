package com.zhj.cloud.user.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * @brief 用户余额投影（来自 wallet 服务）
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserBalance {

    private Long userId;

    private BigDecimal balance;
}
