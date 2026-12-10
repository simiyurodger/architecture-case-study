package com.lending.data.repository.command;

import com.lending.data.entity.NotificationTemplateEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface NotificationTemplateCommandRepository extends JpaRepository<NotificationTemplateEntity, UUID> {
}
