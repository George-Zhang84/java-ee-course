package com.zhj.newshub.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CategorySaveRequest {

    @NotBlank(message = "分类编码不能为空")
    @Pattern(regexp = "^[a-z0-9][a-z0-9-]{1,31}$", message = "编码为 2-32 位小写字母、数字或中划线")
    private String code;

    @NotBlank(message = "分类名称不能为空")
    @Size(max = 50, message = "名称过长")
    private String name;

    @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "颜色格式应为 #RRGGBB")
    private String color = "#A6192E";

    @Size(max = 200, message = "描述过长")
    private String description;

    @Min(value = 0, message = "排序不能为负")
    @Max(value = 9999, message = "排序过大")
    private Integer sortOrder = 0;

    private Integer enabled = 1;
}
