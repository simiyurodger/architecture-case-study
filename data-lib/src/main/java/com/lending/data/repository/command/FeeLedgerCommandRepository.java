package com.lending.data.repository.command;

import com.lending.data.entity.FeeLedgerEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.UUID;

public interface FeeLedgerCommandRepository extends JpaRepository<FeeLedgerEntity, UUID> {

    @Query("SELECT CASE WHEN COUNT(f) > 0 THEN true ELSE false END FROM FeeLedgerEntity f WHERE f.idempotencyKey = :key")
    boolean existsByIdempotencyKey(@Param("key") String key);
}
