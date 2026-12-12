package com.zhj.cloud.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * @brief 权限点实体（user_db.sys_permission）
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@TableName("sys_permission")
public class SysPermission {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** @brief 权限码，如 product:publish */
    private String code;

    private String name;

    /** @brief MENU / BUTTON / API */
    private String type;

    private Long parentId;

    /** @brief 前端路由或接口路径 */
    private String path;

    private String icon;

    private Integer sort;
}
