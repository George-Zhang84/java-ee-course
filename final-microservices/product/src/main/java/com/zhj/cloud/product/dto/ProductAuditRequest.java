package com.zhj.cloud.product.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * @brief 商品审核请求
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
public class ProductAuditRequest {

    @NotNull(message = "审核结论不能为空")
    private Boolean approved;

    /** @brief 审核意见，驳回时必填（Service 校验） */
    @Size(max = 255, message = "审核意见最长 255 个字符")
    private String remark;
}
