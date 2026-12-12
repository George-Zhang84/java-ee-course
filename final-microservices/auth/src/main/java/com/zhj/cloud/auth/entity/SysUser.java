package com.zhj.cloud.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * @brief 用户实体（user_db.sys_user）
 *
 * <p>{@code balance} 是过渡字段：B4 拆分钱包服务后迁移到 {@code wallet_db.wallet_account}，
 * 本服务届时改为通过 Feign 读取余额。保留它是为了让 B2 能独立验收，不必同时依赖三个服务。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@TableName("sys_user")
public class SysUser {

    /** @brief 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** @brief 登录名（唯一） */
    private String username;

    /** @brief BCrypt 密文，绝不出现在任何响应 DTO 中 */
    private String password;

    /** @brief 昵称 */
    private String nickname;

    /** @brief 手机号 */
    private String phone;

    /** @brief 邮箱 */
    private String email;

    /** @brief 头像地址 */
    private String avatar;

    /** @brief 余额（过渡字段） */
    private BigDecimal balance;

    /** @brief 信用分，0~150 */
    private Integer creditScore;

    /** @brief 1 正常 0 禁用 */
    private Integer status;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    /** @brief 逻辑删除标记 */
    private Integer deleted;
}
