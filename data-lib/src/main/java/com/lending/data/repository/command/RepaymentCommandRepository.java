package com.lending.data.repository.command;

import com.lending.data.entity.RepaymentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.UUID;

public interface RepaymentCommandRepository extends JpaRepository<RepaymentEntity, UUID> {

    @Query("SELECT CASE WHEN COUNT(r) > 0 THEN true ELSE false END FROM RepaymentEntity r WHERE r.paymentReference = :paymentReference")
    boolean existsByPaymentReference(@Param("paymentReference") String paymentReference);
}
