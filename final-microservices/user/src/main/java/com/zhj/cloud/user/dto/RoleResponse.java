package com.zhj.cloud.user.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * @brief 角色响应（含已分配权限 id，供权限矩阵回显勾选）
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@Builder
public class RoleResponse {

    private Long id;
    private String code;
    private String name;
    private String description;
    private List<Long> permissionIds;
}
