package com.lending.data.repository.command;

import com.lending.data.entity.CustomerEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.UUID;

public interface CustomerCommandRepository extends JpaRepository<CustomerEntity, UUID> {

    @Modifying
    @Query(value = """
            UPDATE customer_loan_limits
            SET max_limit = :newMaxLimit,
                risk_grade = :riskGrade,
                updated_at = NOW()
            WHERE customer_id = :customerId
              AND utilized_limit <= :newMaxLimit
            """, nativeQuery = true)
    int updateLoanLimit(
            @Param("customerId") UUID customerId,
            @Param("newMaxLimit") BigDecimal newMaxLimit,
            @Param("riskGrade") String riskGrade);

    @Modifying
    @Query(value = """
            UPDATE customer_loan_limits
            SET utilized_limit = utilized_limit + :amount,
                updated_at = NOW()
            WHERE customer_id = :customerId
              AND (utilized_limit + :amount) <= max_limit
            """, nativeQuery = true)
    int reserveLimit(@Param("customerId") UUID customerId, @Param("amount") BigDecimal amount);

    @Modifying
    @Query(value = """
            UPDATE customer_loan_limits
            SET utilized_limit = GREATEST(0, utilized_limit - :amount),
                updated_at = NOW()
            WHERE customer_id = :customerId
            """, nativeQuery = true)
    int releaseLimit(@Param("customerId") UUID customerId, @Param("amount") BigDecimal amount);
}
