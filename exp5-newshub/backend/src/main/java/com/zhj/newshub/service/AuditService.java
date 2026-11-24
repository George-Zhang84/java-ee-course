package com.zhj.newshub.service;

import com.zhj.newshub.entity.SysAuditLog;
import com.zhj.newshub.mapper.SysAuditLogMapper;
import com.zhj.newshub.security.LoginUser;
import com.zhj.newshub.security.SecurityUtils;
import com.zhj.newshub.util.IpUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 管理端操作审计。新闻源配置与抓取任务都属于“可改变数据”的操作，必须留痕。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditService {

    private final SysAuditLogMapper auditLogMapper;

    public void record(String action, String target, String detail, HttpServletRequest request) {
        try {
            LoginUser user = SecurityUtils.currentUserOrNull();
            SysAuditLog entity = new SysAuditLog();
            entity.setUserId(user == null ? null : user.getId());
            entity.setUsername(user == null ? "anonymous" : user.getUsername());
            entity.setAction(action);
            entity.setTarget(target);
            entity.setDetail(detail != null && detail.length() > 900 ? detail.substring(0, 900) : detail);
            entity.setIp(request == null ? null : IpUtil.clientIp(request));
            entity.setCreatedAt(LocalDateTime.now());
            auditLogMapper.insert(entity);
        } catch (Exception e) {
            log.warn("审计日志写入失败 action={} msg={}", action, e.getMessage());
        }
    }
}
