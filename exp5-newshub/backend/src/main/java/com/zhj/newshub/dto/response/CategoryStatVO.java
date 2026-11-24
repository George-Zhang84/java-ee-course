package com.zhj.newshub.dto.response;

import lombok.Data;

@Data
public class CategoryStatVO {

    private Long categoryId;
    private String name;
    private String color;
    private Long count;
}
