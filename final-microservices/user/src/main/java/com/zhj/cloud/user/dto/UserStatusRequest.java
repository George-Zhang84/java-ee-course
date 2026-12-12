package com.zhj.cloud.user.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * @brief 启用/禁用用户请求
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
public class UserStatusRequest {

    @NotNull(message = "状态不能为空")
    @Min(value = 0, message = "状态只能为 0 或 1")
    @Max(value = 1, message = "状态只能为 0 或 1")
    private Integer status;
}
