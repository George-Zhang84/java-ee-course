package com.zhj.newshub.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
public class TaskQuery {

    @Min(1)
    private long page = 1;

    @Min(1)
    @Max(50)
    private long size = 10;

    private Long sourceId;

    private String status;

    private String keyword;
}
