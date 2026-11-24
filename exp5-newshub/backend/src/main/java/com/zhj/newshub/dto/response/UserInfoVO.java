package com.zhj.newshub.dto.response;

import lombok.Data;

@Data
public class UserInfoVO {

    private Long id;
    private String username;
    private String nickname;
    private String email;
    private String role;
    private Integer status;
}
