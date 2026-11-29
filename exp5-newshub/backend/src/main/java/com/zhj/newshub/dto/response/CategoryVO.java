package com.zhj.newshub.dto.response;

import lombok.Data;

@Data
public class CategoryVO {

    private Long id;
    private String code;
    private String name;
    private String color;
    private String description;
    private Integer sortOrder;
    private Integer enabled;
    private Long newsCount;
    private Long sourceCount;
}
