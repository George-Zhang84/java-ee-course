package com.zhj.cloud.user.dto;

import com.zhj.cloud.user.entity.SysPermission;
import lombok.Builder;
import lombok.Data;

/**
 * @brief 权限项响应（前端按 type 分组展示菜单/按钮/接口）
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@Builder
public class PermissionResponse {

    private Long id;
    private String code;
    private String name;
    private String type;
    private Long parentId;
    private Integer sort;

    /**
     * @brief 由实体转换
     * @param permission 权限实体
     * @return 响应对象
     */
    public static PermissionResponse of(SysPermission permission) {
        return PermissionResponse.builder()
                .id(permission.getId())
                .code(permission.getCode())
                .name(permission.getName())
                .type(permission.getType())
                .parentId(permission.getParentId())
                .sort(permission.getSort())
                .build();
    }
}
