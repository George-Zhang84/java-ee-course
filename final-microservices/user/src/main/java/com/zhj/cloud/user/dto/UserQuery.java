package com.zhj.cloud.user.dto;

import lombok.Data;

/**
 * @brief 用户分页查询条件
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
public class UserQuery {

    /** @brief 关键词：用户名/昵称/手机号模糊匹配 */
    private String keyword;

    /** @brief 1 正常 0 禁用，null 表示全部 */
    private Integer status;

    private Integer page = 1;

    private Integer size = 10;
}
