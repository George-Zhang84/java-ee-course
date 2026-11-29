package com.zhj.newshub.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ScheduleSaveRequest {

    @NotBlank(message = "cron 不能为空")
    @Size(max = 80, message = "cron 过长")
    private String cron;

    @Min(value = 1, message = "至少抓 1 页")
    @Max(value = 50, message = "最多抓 50 页")
    private Integer maxPages = 3;

    private Boolean enabled = false;
}
