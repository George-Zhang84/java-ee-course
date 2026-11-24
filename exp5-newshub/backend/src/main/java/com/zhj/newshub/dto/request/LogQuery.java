package com.zhj.newshub.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
public class LogQuery {

    @Min(1)
    private long page = 1;

    @Min(1)
    @Max(100)
    private long size = 30;

    private String level;

    private String stage;
}
