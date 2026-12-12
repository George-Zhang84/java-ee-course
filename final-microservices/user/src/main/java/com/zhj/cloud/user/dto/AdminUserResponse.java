package com.zhj.cloud.user.dto;

import com.zhj.cloud.user.entity.SysUser;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * @brief 管理端用户列表项（含角色，不含密码）
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@Builder
public class AdminUserResponse {

    private Long id;
    private String username;
    private String nickname;
    private String phone;
    private String email;
    private BigDecimal balance;
    private Integer creditScore;
    private Integer status;
    private List<String> roles;
    private LocalDateTime createTime;

    /**
     * @brief 由实体转换
     * @param user 用户实体
     * @param roles 角色码列表
     * @return 响应对象
     */
    public static AdminUserResponse of(SysUser user, List<String> roles) {
        return AdminUserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .nickname(user.getNickname())
                .phone(user.getPhone())
                .email(user.getEmail())
                .balance(user.getBalance())
                .creditScore(user.getCreditScore())
                .status(user.getStatus())
                .roles(roles)
                .createTime(user.getCreateTime())
                .build();
    }
}
