package com.zhj.cloud.user.entity;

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

    private String code;

    private String name;

    private String type;

    private Long parentId;

    private String path;

    private String icon;

    private Integer sort;
}
