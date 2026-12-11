package com.lending.common.audit;

import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

@Slf4j
@Aspect
@Component
public class ServiceOperationLoggingAspect {

    @Around("within(@org.springframework.stereotype.Service *)")
    public Object logOperation(ProceedingJoinPoint joinPoint) throws Throwable {
        long startedAt = System.nanoTime();
        try {
            Object result = joinPoint.proceed();
            log.info(
                    "operation={} outcome=success durationMs={}",
                    joinPoint.getSignature().toShortString(),
                    (System.nanoTime() - startedAt) / 1_000_000
            );
            return result;
        } catch (Throwable ex) {
            log.warn(
                    "operation={} outcome=failure durationMs={} errorType={}",
                    joinPoint.getSignature().toShortString(),
                    (System.nanoTime() - startedAt) / 1_000_000,
                    ex.getClass().getSimpleName()
            );
            throw ex;
        }
    }
}
