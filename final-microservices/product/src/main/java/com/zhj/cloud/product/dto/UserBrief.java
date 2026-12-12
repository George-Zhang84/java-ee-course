package com.zhj.cloud.product.dto;

import lombok.Builder;
import lombok.Data;

/**
 * @brief 用户简要信息（product 服务通过 Feign 从 user 服务批量获取）
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@Builder
public class UserBrief {

    private Long id;
    private String nickname;
    private String avatar;
    private Integer creditScore;
}
