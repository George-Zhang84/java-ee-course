package com.zhj.newshub.service;

import com.zhj.newshub.dto.request.LoginRequest;
import com.zhj.newshub.dto.request.RegisterRequest;
import com.zhj.newshub.dto.response.LoginResponse;
import com.zhj.newshub.dto.response.UserInfoVO;
import com.zhj.newshub.security.LoginUser;

public interface AuthService {

    LoginResponse login(LoginRequest request, String ip);

    LoginResponse register(RegisterRequest request, String ip);

    void logout(String token);

    UserInfoVO me(LoginUser loginUser);
}
