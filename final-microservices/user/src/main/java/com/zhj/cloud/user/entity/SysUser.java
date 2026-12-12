package com.zhj.cloud.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * @brief 用户实体（user_db.sys_user）
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@TableName("sys_user")
public class SysUser {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String username;

    /** @brief BCrypt 密文，不出现在任何响应 DTO */
    private String password;

    private String nickname;

    private String phone;

    private String email;

    private String avatar;

    /** @brief 过渡字段，B4 迁移到 wallet_db */
    private BigDecimal balance;

    private Integer creditScore;

    private Integer status;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private Integer deleted;
}
