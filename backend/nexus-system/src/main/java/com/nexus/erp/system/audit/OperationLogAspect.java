package com.nexus.erp.system.audit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexus.erp.common.context.LoginUser;
import com.nexus.erp.common.context.TenantContext;
import com.nexus.erp.common.context.UserContext;
import com.nexus.erp.system.entity.SysOperationLog;
import com.nexus.erp.system.mapper.SysOperationLogMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;

@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class OperationLogAspect {

    private static final int MAX_PARAM_LEN = 2000;
    private static final int MAX_ERR_LEN = 500;

    private final SysOperationLogMapper operationLogMapper;
    private final ObjectMapper objectMapper;

    @Around("@annotation(operationLog)")
    public Object around(ProceedingJoinPoint joinPoint, OperationLog operationLog) throws Throwable {
        long start = System.currentTimeMillis();
        LoginUser loginUser = UserContext.get();
        Long tenantId = loginUser != null ? loginUser.getTenantId() : TenantContext.getTenantId();
        Long userId = loginUser != null ? loginUser.getUserId() : null;
        Long deptId = loginUser != null ? loginUser.getDeptId() : null;
        String ip = resolveClientIp();
        String method = joinPoint.getSignature().toShortString();
        String params = serializeParams(joinPoint.getArgs());

        String status = "SUCCESS";
        String errorMsg = null;
        try {
            return joinPoint.proceed();
        } catch (Throwable ex) {
            status = "FAILED";
            errorMsg = truncate(ex.getMessage(), MAX_ERR_LEN);
            throw ex;
        } finally {
            long costMs = System.currentTimeMillis() - start;
            if (tenantId != null) {
                SysOperationLog entry = new SysOperationLog();
                entry.setTenantId(tenantId);
                entry.setUserId(userId);
                entry.setDeptId(deptId);
                entry.setModule(operationLog.module());
                entry.setAction(operationLog.action());
                entry.setMethod(method);
                entry.setRequestParams(params);
                entry.setStatus(status);
                entry.setErrorMsg(errorMsg);
                entry.setCostMs(costMs);
                entry.setIp(ip);
                entry.setCreatedAt(LocalDateTime.now());

                CompletableFuture.runAsync(() -> {
                    try {
                        TenantContext.runWithTenant(tenantId, () -> operationLogMapper.insert(entry));
                    } catch (Exception e) {
                        log.warn("Failed to persist operation log: {}", e.getMessage());
                    }
                });
            }
        }
    }

    private String serializeParams(Object[] args) {
        if (args == null || args.length == 0) {
            return "[]";
        }
        try {
            List<Object> filtered = Arrays.stream(args)
                    .filter(arg -> !(arg instanceof HttpServletRequest))
                    .toList();
            String json = objectMapper.writeValueAsString(filtered);
            json = json.replaceAll("(?i)(\"(?:password|passwordHash|token|secret)\"\\s*:\\s*\")([^\"]*)(\")", "$1***$3");
            return truncate(json, MAX_PARAM_LEN);
        } catch (Exception e) {
            return "[unserializable]";
        }
    }

    private String resolveClientIp() {
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs == null) {
            return "unknown";
        }
        HttpServletRequest req = attrs.getRequest();
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        return req.getRemoteAddr();
    }

    private String truncate(String str, int maxLen) {
        if (str == null || str.length() <= maxLen) {
            return str;
        }
        return str.substring(0, maxLen);
    }
}
