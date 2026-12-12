package com.zhj.cloud.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * @brief 角色实体（user_db.sys_role）
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@TableName("sys_role")
public class SysRole {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** @brief 角色编码：SUPER_ADMIN / ADMIN / USER / SELLER */
    private String code;

    /** @brief 角色名称 */
    private String name;

    private String description;

    private LocalDateTime createTime;
}
