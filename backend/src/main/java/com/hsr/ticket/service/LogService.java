package com.hsr.ticket.service;

import com.hsr.ticket.common.AuthContext;
import com.hsr.ticket.domain.OperationLog;
import com.hsr.ticket.mapper.OperationLogMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 操作日志服务：登录、支付、退票等关键操作落库。
 */
@Service
public class LogService {

    private static final Logger log = LoggerFactory.getLogger(LogService.class);

    private final OperationLogMapper logMapper;

    public LogService(OperationLogMapper logMapper) {
        this.logMapper = logMapper;
    }

    public void record(String action, String target, String detail, boolean success) {
        AuthContext.CurrentUser user = AuthContext.get();
        record(user == null ? null : user.userId(),
                user == null ? null : user.username(),
                action, target, detail, success);
    }

    /**
     * 显式指定操作人。用于登录/注册这类「会话还没建立、AuthContext 为空」的场景，
     * 否则日志里的用户名会显示成「—」。
     */
    public void record(Long userId, String username, String action, String target,
                       String detail, boolean success) {
        try {
            OperationLog entity = new OperationLog();
            entity.setUserId(userId);
            entity.setUsername(username);
            entity.setAction(action);
            entity.setTarget(target);
            entity.setDetail(detail != null && detail.length() > 480 ? detail.substring(0, 480) : detail);
            entity.setIp(currentIp());
            entity.setSuccess(success ? 1 : 0);
            logMapper.insert(entity);
        } catch (Exception e) {
            // 日志失败不能影响主流程
            log.warn("write operation log failed: {}", e.getMessage());
        }
    }

    public void record(String action, String target, String detail) {
        record(action, target, detail, true);
    }

    private String currentIp() {
        try {
            ServletRequestAttributes attrs =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs == null) {
                return null;
            }
            HttpServletRequest request = attrs.getRequest();
            String forwarded = request.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                return forwarded.split(",")[0].trim();
            }
            return request.getRemoteAddr();
        } catch (Exception e) {
            return null;
        }
    }
}