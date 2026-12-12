package com.zhj.cloud.user.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @brief 用户-角色码投影（批量查询用户列表时避免 N+1）
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserRoleCode {

    private Long userId;

    private String code;
}
