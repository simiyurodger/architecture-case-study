package com.lending.data.repository.command;

import com.lending.data.entity.AuditLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AuditLogCommandRepository extends JpaRepository<AuditLogEntity, UUID> {
}
