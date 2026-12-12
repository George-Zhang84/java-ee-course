package com.zhj.cloud.common.result;

import com.fasterxml.jackson.annotation.JsonIgnore;

import java.io.Serializable;

/**
 * 统一响应体，与实验四保持完全一致：{@code {code, message, data, traceId}}。
 *
 * <p>前端 axios 拦截器只认这个结构，迁移微服务时接口契约不变，
 * 所以前端除 baseURL 外无需任何改动。
 *
 * <p>刻意手写 getter/setter 而不依赖 Lombok：common 会被 Gateway（WebFlux）
 * 与各业务服务（Servlet）同时引用，减少编译期依赖更容易排查问题。
 *
 * @param <T> 业务数据类型
 */
public class Result<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 0 表示成功，其余见 {@link ResultCode} */
    private int code;

    private String message;

    private T data;

    /** 链路追踪号：网关生成，全链路透传，便于日志检索 */
    private String traceId;

    public Result() {
    }

    public Result(int code, String message, T data, String traceId) {
        this.code = code;
        this.message = message;
        this.data = data;
        this.traceId = traceId;
    }

    public static <T> Result<T> ok() {
        return new Result<>(ResultCode.SUCCESS.getCode(), ResultCode.SUCCESS.getMessage(), null, null);
    }

    public static <T> Result<T> ok(T data) {
        return new Result<>(ResultCode.SUCCESS.getCode(), ResultCode.SUCCESS.getMessage(), data, null);
    }

    /**
     * @brief 带自定义提示的成功响应
     *
     * 与实验四的 {@code Result.ok(message, data)} 对齐，前端可直接展示 message。
     *
     * @param message 提示信息
     * @param data 业务数据
     * @param <T> 数据类型
     * @return 成功响应
     */
    public static <T> Result<T> ok(String message, T data) {
        return new Result<>(ResultCode.SUCCESS.getCode(), message, data, null);
    }

    public static <T> Result<T> fail(ResultCode resultCode) {
        return new Result<>(resultCode.getCode(), resultCode.getMessage(), null, null);
    }

    public static <T> Result<T> fail(ResultCode resultCode, String message) {
        return new Result<>(resultCode.getCode(), message, null, null);
    }

    public static <T> Result<T> fail(int code, String message) {
        return new Result<>(code, message, null, null);
    }

    /** 链式填充 traceId，避免每个返回点都手写一遍 */
    public Result<T> withTraceId(String traceId) {
        this.traceId = traceId;
        return this;
    }

    /** 成功判定：仅供服务端判断，不出现在 JSON 里（否则会多出 success 字段，破坏与实验四一致的响应契约） */
    @JsonIgnore
    public boolean isSuccess() {
        return this.code == ResultCode.SUCCESS.getCode();
    }

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }

    public String getTraceId() {
        return traceId;
    }

    public void setTraceId(String traceId) {
        this.traceId = traceId;
    }

    @Override
    public String toString() {
        return "Result{code=" + code + ", message='" + message + "', traceId='" + traceId + "'}";
    }
}
