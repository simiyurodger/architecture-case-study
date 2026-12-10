package com.lending.data.repository.command;

import com.lending.data.entity.OutboxEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Repository
public interface OutboxEventCommandRepository extends JpaRepository<OutboxEventEntity, UUID> {

        @Query(value = """
                        WITH claimed AS (
                            SELECT id FROM outbox_events
                            WHERE status = 'PENDING'
                            ORDER BY created_at ASC
                            LIMIT :batchSize
                            FOR UPDATE SKIP LOCKED
                        )
                        UPDATE outbox_events o
                        SET retry_count = o.retry_count + 1
                        FROM claimed
                        WHERE o.id = claimed.id
                        RETURNING o.*
                        """, nativeQuery = true)
        List<OutboxEventEntity> claimPendingBatch(@Param("batchSize") int batchSize);

        @Modifying
        @Query(value = """
                        UPDATE outbox_events
                        SET status = 'PROCESSED', processed_at = :processedAt
                        WHERE id = :id
                        """, nativeQuery = true)
        void markPublished(@Param("id") UUID id, @Param("publishedAt") Instant publishedAt);

        @Modifying
        @Query(value = """
                        UPDATE outbox_events
                        SET status = :status, retry_count = :retryCount
                        WHERE id = :id
                        """, nativeQuery = true)
        void recordFailure(
                        @Param("id") UUID id,
                        @Param("status") String status,
                        @Param("retryCount") int retryCount);
}
