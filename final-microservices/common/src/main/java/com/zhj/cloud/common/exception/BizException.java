package com.zhj.cloud.common.exception;

import com.zhj.cloud.common.result.ResultCode;

/**
 * 业务异常：由 Service 层主动抛出，全局异常处理器统一转成 Result。
 *
 * <p>约定：不做堆栈打印刷屏（业务异常是预期内的），但保留完整堆栈供 DEBUG 级别查看。
 */
public class BizException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final int code;

    public BizException(String message) {
        super(message);
        this.code = ResultCode.BUSINESS_ERROR.getCode();
    }

    public BizException(ResultCode resultCode) {
        super(resultCode.getMessage());
        this.code = resultCode.getCode();
    }

    public BizException(ResultCode resultCode, String message) {
        super(message);
        this.code = resultCode.getCode();
    }

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    public int getCode() {
        return code;
    }

    /** 业务异常无需堆栈，降低日志量与构造开销 */
    @Override
    public synchronized Throwable fillInStackTrace() {
        return this;
    }
}
