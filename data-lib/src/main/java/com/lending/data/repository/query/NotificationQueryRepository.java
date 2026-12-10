package com.lending.data.repository.query;

import com.lending.data.entity.NotificationLogEntity;
import com.lending.data.entity.NotificationTemplateEntity;
import com.lending.data.enums.DomainEnums.Channel;
import com.lending.data.repository.ReadOnlyRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Transactional(readOnly = true)
public interface NotificationQueryRepository extends ReadOnlyRepository<NotificationTemplateEntity, UUID> {

    @Query("""
            SELECT t FROM NotificationTemplateEntity t
            WHERE t.eventType = :eventType
              AND t.channel = :channel
              AND t.active = true
              AND t.customerSegment IN (:segment, 'ALL')
            ORDER BY CASE WHEN t.customerSegment = :segment THEN 0 ELSE 1 END
            """)
    List<NotificationTemplateEntity> findMatchingTemplates(
            @Param("eventType") String eventType,
            @Param("channel") Channel channel,
            @Param("segment") String segment);

    @Query("SELECT CASE WHEN COUNT(n) > 0 THEN true ELSE false END FROM NotificationLogEntity n WHERE n.outboxEventId = :outboxEventId")
    boolean existsByOutboxEventId(@Param("outboxEventId") UUID outboxEventId);

    @Query("SELECT n FROM NotificationLogEntity n WHERE n.customerId = :customerId ORDER BY n.sentAt DESC")
    List<NotificationLogEntity> findLogsByCustomerId(@Param("customerId") UUID customerId);

    @Query("SELECT t FROM NotificationTemplateEntity t WHERE t.id = :id")
    Optional<NotificationTemplateEntity> findTemplateById(@Param("id") UUID id);
}
