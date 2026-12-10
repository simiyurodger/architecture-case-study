package com.lending.data.repository.command;

import com.lending.data.entity.OutboxEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface OutboxCommandRepository extends JpaRepository<OutboxEventEntity, UUID> {

    @Query(value = """
            SELECT * FROM outbox_events
            WHERE status = 'PENDING'
            ORDER BY created_at ASC
            LIMIT :batchSize
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<OutboxEventEntity> claimPendingBatch(@Param("batchSize") int batchSize);

    @Modifying
    @Query(value = """
            UPDATE outbox_events
            SET status = 'PROCESSED', processed_at = NOW()
            WHERE id = :id
            """, nativeQuery = true)
    void markProcessed(@Param("id") UUID id);

    @Modifying
    @Query(value = """
            UPDATE outbox_events
            SET retry_count = retry_count + 1,
                status = CASE WHEN retry_count + 1 >= 5 THEN 'FAILED' ELSE 'PENDING' END
            WHERE id = :id
            """, nativeQuery = true)
    void incrementRetryOrFail(@Param("id") UUID id);
}
