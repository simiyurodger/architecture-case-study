package com.lending.data.repository.query;

import com.lending.data.entity.CustomerEntity;
import com.lending.data.repository.ReadOnlyRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Transactional(readOnly = true)
public interface CustomerQueryRepository extends ReadOnlyRepository<CustomerEntity, UUID> {

    @Query("SELECT c FROM CustomerEntity c LEFT JOIN FETCH c.loanLimit WHERE c.id = :id")
    Optional<CustomerEntity> findWithLimitById(@Param("id") UUID id);

    @Query("SELECT c FROM CustomerEntity c LEFT JOIN FETCH c.loanLimit WHERE c.email = :email")
    Optional<CustomerEntity> findByEmail(@Param("email") String email);

    @Query("SELECT c FROM CustomerEntity c LEFT JOIN FETCH c.loanLimit ORDER BY c.createdAt DESC")
    List<CustomerEntity> findAllWithLimits();

    boolean existsByEmailOrPhoneNumber(String email, String phoneNumber);

    @Query(value = """
            SELECT (max_limit - utilized_limit)
            FROM customer_loan_limits
            WHERE customer_id = :customerId
            """, nativeQuery = true)
    Optional<BigDecimal> findAvailableLimitByCustomerId(@Param("customerId") UUID customerId);
}
