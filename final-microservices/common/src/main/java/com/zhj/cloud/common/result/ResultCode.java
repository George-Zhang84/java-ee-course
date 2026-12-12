package com.zhj.cloud.common.result;

/**
 * 统一错误码，与实验四逐一对齐，前端无需改动判断逻辑。
 *
 * <p>分段规则：
 * <ul>
 *   <li>0：成功</li>
 *   <li>1xxx：请求/认证/权限层问题（网关与过滤器产出）</li>
 *   <li>2xxx：业务规则拒绝（各服务产出）</li>
 *   <li>5xxx：系统与依赖故障（含熔断降级）</li>
 * </ul>
 */
public enum ResultCode {

    SUCCESS(0, "ok"),

    PARAM_ERROR(1001, "参数错误"),
    UNAUTHORIZED(1002, "未登录或登录已过期，请重新登录"),
    FORBIDDEN(1003, "没有权限执行该操作"),
    NOT_FOUND(1004, "资源不存在"),
    TOO_MANY_REQUESTS(1005, "操作过于频繁，请稍后再试"),
    INVALID_SIGNATURE(1006, "内部调用签名校验失败"),

    BUSINESS_ERROR(2001, "业务规则不允许该操作"),
    STATE_CONFLICT(2002, "数据状态已变更，请刷新后重试"),
    NOT_OWNER(2003, "无权操作他人的资源"),
    INSUFFICIENT_BALANCE(2004, "账户余额不足"),

    SYSTEM_ERROR(5000, "系统繁忙，请稍后重试"),
    UPLOAD_REJECTED(5001, "文件类型或大小不符合要求"),
    SERVICE_UNAVAILABLE(5003, "依赖服务暂时不可用，请稍后重试"),
    GATEWAY_ERROR(5004, "网关转发失败");

    private final int code;
    private final String message;

    ResultCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}
