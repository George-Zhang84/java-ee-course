package com.zhj.newshub.security;

import com.zhj.newshub.common.BizException;
import com.zhj.newshub.common.ResultCode;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 当前登录用户的静态访问入口。
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static LoginUser currentUserOrNull() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }
        Object principal = authentication.getPrincipal();
        return principal instanceof LoginUser user ? user : null;
    }

    public static LoginUser requireUser() {
        LoginUser user = currentUserOrNull();
        if (user == null) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        return user;
    }

    public static Long currentUserIdOrNull() {
        LoginUser user = currentUserOrNull();
        return user == null ? null : user.getId();
    }
}
