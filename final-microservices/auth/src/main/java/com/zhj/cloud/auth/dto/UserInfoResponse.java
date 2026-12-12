package com.zhj.cloud.auth.dto;

import com.zhj.cloud.auth.entity.SysUser;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * @brief 用户信息响应（登录、注册、/me 共用）
 *
 * <p>刻意不含 password 字段：实体与 DTO 分离，从类型上杜绝密码泄露。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserInfoResponse {

    private Long id;
    private String username;
    private String nickname;
    private String phone;
    private String email;
    private String avatar;
    private BigDecimal balance;
    private Integer creditScore;
    private Integer status;
    private Set<String> roles;
    private Set<String> permissions;
    private LocalDateTime createTime;

    /**
     * @brief 由实体转换，不含角色与权限（由调用方补）
     * @param user 用户实体
     * @return 响应对象
     */
    public static UserInfoResponse of(SysUser user) {
        return UserInfoResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .nickname(user.getNickname())
                .phone(user.getPhone())
                .email(user.getEmail())
                .avatar(user.getAvatar())
                // 余额已迁移到 wallet_db（B4），认证服务不再返回该值，前端改为独立查询 /api/wallet
                .creditScore(user.getCreditScore())
                .status(user.getStatus())
                .roles(new LinkedHashSet<>())
                .permissions(new LinkedHashSet<>())
                .createTime(user.getCreateTime())
                .build();
    }
}
