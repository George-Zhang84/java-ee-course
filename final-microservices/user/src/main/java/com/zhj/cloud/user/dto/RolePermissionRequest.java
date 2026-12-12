package com.zhj.cloud.user.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * @brief 角色权限重新分配请求（全量覆盖）
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
public class RolePermissionRequest {

    @NotNull(message = "权限 id 列表不能为空")
    private List<Long> permissionIds;
}
