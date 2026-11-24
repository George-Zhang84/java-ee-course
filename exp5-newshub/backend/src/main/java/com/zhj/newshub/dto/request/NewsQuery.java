package com.zhj.newshub.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 新闻列表查询参数。排序字段走白名单，绝不把前端字符串拼进 SQL。
 */
@Data
public class NewsQuery {

    @Min(value = 1, message = "页码从 1 开始")
    private long page = 1;

    @Min(value = 1, message = "每页至少 1 条")
    @Max(value = 50, message = "每页最多 50 条")
    private long size = 10;

    private Long categoryId;

    private String keyword;

    @Pattern(regexp = "latest|hot|oldest", message = "排序只支持 latest/hot/oldest")
    private String sort = "latest";
}
