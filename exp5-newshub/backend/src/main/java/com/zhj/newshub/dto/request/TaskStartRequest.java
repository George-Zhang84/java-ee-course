package com.zhj.newshub.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class TaskStartRequest {

    @NotNull(message = "请选择新闻源")
    private Long sourceId;

    @Pattern(regexp = "FULL|INCREMENTAL", message = "模式只支持 FULL/INCREMENTAL")
    private String mode = "INCREMENTAL";

    @Min(value = 1, message = "至少抓 1 页")
    @Max(value = 50, message = "最多抓 50 页")
    private Integer maxPages;
}
