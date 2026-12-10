package com.lending.data.repository.command;

import com.lending.data.entity.NotificationLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface NotificationLogCommandRepository extends JpaRepository<NotificationLogEntity, UUID> {
}
