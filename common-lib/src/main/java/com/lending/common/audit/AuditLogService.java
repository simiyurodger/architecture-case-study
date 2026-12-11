package com.lending.common.audit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lending.data.entity.AuditLogEntity;
import com.lending.data.repository.command.AuditLogCommandRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final AuditLogCommandRepository auditLogRepository;
    private final ObjectMapper objectMapper;

    public void record(
            String operation,
            String entityType,
            UUID entityId,
            Object oldValue,
            Object newValue
    ) {
        try {
            auditLogRepository.save(AuditLogEntity.builder()
                    .operation(operation)
                    .entityType(entityType)
                    .entityId(entityId)
                    .oldValue(oldValue == null ? null : objectMapper.writeValueAsString(oldValue))
                    .newValue(newValue == null ? null : objectMapper.writeValueAsString(newValue))
                    .correlationId(MDC.get("correlationId"))
                    .build());
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to record audit log", ex);
        }
    }
}
