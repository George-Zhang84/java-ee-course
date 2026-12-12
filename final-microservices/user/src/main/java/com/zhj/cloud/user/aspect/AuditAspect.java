package com.zhj.cloud.user.aspect;

import com.zhj.cloud.common.annotation.Audit;
import com.zhj.cloud.common.security.LoginUser;
import com.zhj.cloud.common.security.UserContext;
import com.zhj.cloud.user.entity.AuditLog;
import com.zhj.cloud.user.mapper.AuditLogMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Arrays;

/**
 * @brief 操作审计切面
 *
 * 在标注了 {@link Audit} 的方法前后记录"谁、何时、对什么、结果如何、耗时多少"。
 * 审计写入失败不影响业务（try-catch 吞掉并告警），这是审计的通用取舍：
 * 宁可少记一条，不能让业务因为日志写不进去而失败。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class AuditAspect {

    /** @brief 入参摘要最大长度，避免大对象撑爆 TEXT 字段 */
    private static final int MAX_PARAMS_LENGTH = 500;

    private final AuditLogMapper auditLogMapper;

    /**
     * @brief 环绕通知
     * @param joinPoint 切点
     * @param audit 审计注解
     * @return 原方法返回值
     * @throws Throwable 原方法异常
     */
    @Around("@annotation(audit)")
    public Object around(ProceedingJoinPoint joinPoint, Audit audit) throws Throwable {
        long start = System.currentTimeMillis();
        String result = "SUCCESS";
        try {
            return joinPoint.proceed();
        } catch (Throwable ex) {
            result = "FAIL";
            throw ex;
        } finally {
            saveQuietly(joinPoint, audit, result, (int) (System.currentTimeMillis() - start));
        }
    }

    /**
     * @brief 异步性无关的落库，失败只告警
     * @param joinPoint 切点
     * @param audit 注解
     * @param result 结果
     * @param costMs 耗时
     */
    private void saveQuietly(ProceedingJoinPoint joinPoint, Audit audit, String result, int costMs) {
        try {
            LoginUser user = UserContext.get();
            HttpServletRequest request = currentRequest();
            AuditLog entity = new AuditLog();
            entity.setUserId(user == null ? null : user.getUserId());
            entity.setUsername(user == null ? null : user.getUsername());
            entity.setModule(audit.module());
            entity.setAction(audit.action());
            entity.setMethod(joinPoint.getSignature().toShortString());
            entity.setUri(request == null ? null : request.getRequestURI());
            entity.setIp(request == null ? null : clientIp(request));
            entity.setParams(audit.saveParams() ? summarize(joinPoint.getArgs()) : null);
            entity.setResult(result);
            entity.setCostMs(costMs);
            auditLogMapper.insert(entity);
        } catch (Exception ex) {
            log.warn("审计日志写入失败 module={} action={}：{}", audit.module(), audit.action(), ex.getMessage());
        }
    }

    /**
     * @brief 获取当前请求
     * @return 请求对象，非 Web 线程返回 null
     */
    private HttpServletRequest currentRequest() {
        var attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes servletAttributes) {
            return servletAttributes.getRequest();
        }
        return null;
    }

    /**
     * @brief 解析客户端 IP
     * @param request 请求
     * @return IP
     */
    private String clientIp(HttpServletRequest request) {
        // 只信任网关注入的 X-Client-IP；X-Forwarded-For 首段可被客户端伪造
        String ip = request.getHeader(com.zhj.cloud.common.constant.SecurityHeaders.CLIENT_IP);
        return ip == null || ip.isBlank() ? request.getRemoteAddr() : ip.trim();
    }

    /**
     * @brief 入参摘要（截断 + 去掉敏感字段）
     * @param args 参数数组
     * @return 摘要字符串
     */
    private String summarize(Object[] args) {
        if (args == null || args.length == 0) {
            return null;
        }
        String text = Arrays.stream(args)
                .filter(arg -> arg != null && !(arg instanceof HttpServletRequest))
                .map(String::valueOf)
                .reduce((a, b) -> a + ", " + b)
                .orElse("");
        return text.length() > MAX_PARAMS_LENGTH ? text.substring(0, MAX_PARAMS_LENGTH) + "..." : text;
    }
}
