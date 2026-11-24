package com.zhj.newshub.common;

import lombok.Getter;

/**
 * 业务错误码。
 *
 * <p>分段规则：1xxx 请求/认证，2xxx 业务规则，3xxx 抓取，5xxx 系统。
 * 只允许追加，禁止修改已有编码，避免前端判断失效。
 */
@Getter
public enum ResultCode {

    SUCCESS(0, "ok"),

    PARAM_ERROR(1001, "参数不合法"),
    UNAUTHORIZED(1002, "登录状态已失效，请重新登录"),
    FORBIDDEN(1003, "没有权限执行该操作"),
    NOT_FOUND(1004, "资源不存在"),
    TOO_MANY_REQUESTS(1005, "操作过于频繁，请稍后再试"),
    METHOD_NOT_ALLOWED(1006, "请求方法不支持"),

    BIZ_ERROR(2001, "业务操作失败"),
    STATE_CONFLICT(2002, "当前状态不允许该操作"),
    OWNERSHIP_DENIED(2003, "无权操作他人资源"),
    REPEAT_SUBMIT(2004, "请勿重复提交"),
    TASK_RUNNING(2005, "该新闻源已有任务在运行"),
    USER_DISABLED(2006, "账号已被禁用"),

    SOURCE_CONFIG_ERROR(3001, "新闻源配置不合法"),
    FETCH_ERROR(3002, "页面抓取失败"),
    PARSE_ERROR(3003, "页面解析失败"),
    IMAGE_ERROR(3004, "图片处理失败"),

    SYSTEM_ERROR(5000, "系统繁忙，请稍后再试"),
    FILE_ERROR(5001, "文件不符合要求");

    private final int code;
    private final String message;

    ResultCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
