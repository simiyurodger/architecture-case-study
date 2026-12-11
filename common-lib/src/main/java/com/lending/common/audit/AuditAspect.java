package com.lending.common.audit;

import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.UUID;

@Aspect
@Component
@RequiredArgsConstructor
public class AuditAspect {

    private final AuditLogService auditLogService;

    @Around("@annotation(auditOperation)")
    public Object recordAudit(ProceedingJoinPoint joinPoint, AuditOperation auditOperation) throws Throwable {
        Object result = joinPoint.proceed();
        UUID entityId = extractEntityId(result, joinPoint.getArgs());
        if (entityId != null) {
            auditLogService.record(
                    auditOperation.operation(),
                    auditOperation.entityType(),
                    entityId,
                    null,
                    null
            );
        }
        return result;
    }

    private UUID extractEntityId(Object result, Object[] arguments) {
        if (result != null) {
            try {
                Method idMethod = result.getClass().getMethod("id");
                Object id = idMethod.invoke(result);
                if (id instanceof UUID uuid) {
                    return uuid;
                }
            } catch (ReflectiveOperationException ignored) {
            }
        }

        for (Object argument : arguments) {
            if (argument instanceof UUID uuid) {
                return uuid;
            }
        }
        return null;
    }
}
