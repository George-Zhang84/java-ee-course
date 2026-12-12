package com.zhj.cloud.common.web;

import com.zhj.cloud.common.exception.BizException;
import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.common.result.ResultCode;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.stream.Collectors;

/**
 * @brief 全局异常处理器
 *
 * 把各类异常统一收敛成 {@code Result{code,message,data,traceId}}，前端只按 code 分支。
 * 与实验四保持一致：业务异常返回 HTTP 200 + 业务码，只有"资源不存在"返回 404
 * （否则前端静态资源 404 会被误判为系统异常）。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * @brief 业务异常：预期内的规则拒绝
     * @param ex 业务异常
     * @return 统一响应体，HTTP 200
     */
    @ExceptionHandler(BizException.class)
    public Result<Void> handleBizException(BizException ex) {
        log.info("业务异常 code={} message={}", ex.getCode(), ex.getMessage());
        return Result.<Void>fail(ex.getCode(), ex.getMessage()).withTraceId(currentTraceId());
    }

    /**
     * @brief 请求体参数校验失败（@Valid）
     * @param ex 校验异常
     * @return 1001 + 具体字段提示
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleInvalidBody(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("；"));
        return Result.<Void>fail(ResultCode.PARAM_ERROR, message.isBlank() ? "参数错误" : message)
                .withTraceId(currentTraceId());
    }

    /**
     * @brief 方法参数约束校验失败（@RequestParam 上的校验）
     * @param ex 校验异常
     * @return 1001
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public Result<Void> handleConstraintViolation(ConstraintViolationException ex) {
        String message = ex.getConstraintViolations().stream()
                .map(item -> item.getMessage())
                .collect(Collectors.joining("；"));
        return Result.<Void>fail(ResultCode.PARAM_ERROR, message.isBlank() ? "参数错误" : message)
                .withTraceId(currentTraceId());
    }

    /**
     * @brief 缺少必填请求参数
     * @param ex 异常
     * @return 1001
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public Result<Void> handleMissingParam(MissingServletRequestParameterException ex) {
        return Result.<Void>fail(ResultCode.PARAM_ERROR, "缺少参数：" + ex.getParameterName())
                .withTraceId(currentTraceId());
    }

    /**
     * @brief 参数类型不匹配（如 id 传了字母）
     * @param ex 异常
     * @return 1001
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public Result<Void> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return Result.<Void>fail(ResultCode.PARAM_ERROR, "参数格式不正确：" + ex.getName())
                .withTraceId(currentTraceId());
    }

    /**
     * @brief 上传文件超过大小限制
     * @param ex 异常
     * @return 5001
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public Result<Void> handleMaxUploadSize(MaxUploadSizeExceededException ex) {
        return Result.<Void>fail(ResultCode.UPLOAD_REJECTED, "文件大小超出限制（单文件最大 5MB）")
                .withTraceId(currentTraceId());
    }

    /**
     * @brief 静态资源或路由不存在：必须返回 HTTP 404
     * @param ex 异常
     * @return 404 + 1004
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Result<Void>> handleNoResource(NoResourceFoundException ex) {
        Result<Void> body = Result.<Void>fail(ResultCode.NOT_FOUND, "资源不存在")
                .withTraceId(currentTraceId());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
    }

    /**
     * @brief 兜底异常：记录完整堆栈，对外不泄露内部细节
     * @param ex 未知异常
     * @return 5000
     */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleUnknown(Exception ex) {
        log.error("未捕获异常 traceId={}", currentTraceId(), ex);
        return Result.<Void>fail(ResultCode.SYSTEM_ERROR).withTraceId(currentTraceId());
    }

    /**
     * @brief 读取 MDC 中的 traceId
     * @return traceId，可能为 null
     */
    private String currentTraceId() {
        return MDC.get("traceId");
    }
}
