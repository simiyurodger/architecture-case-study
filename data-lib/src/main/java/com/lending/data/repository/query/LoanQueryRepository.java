package com.lending.data.repository.query;

import com.lending.data.entity.FeeLedgerEntity;
import com.lending.data.entity.InstallmentEntity;
import com.lending.data.entity.LoanEntity;
import com.lending.data.entity.RepaymentEntity;
import com.lending.data.repository.ReadOnlyRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Transactional(readOnly = true)
public interface LoanQueryRepository extends ReadOnlyRepository<LoanEntity, UUID> {

    @Query("SELECT l FROM LoanEntity l LEFT JOIN FETCH l.installments WHERE l.id = :id")
    Optional<LoanEntity> findWithInstallmentsById(@Param("id") UUID id);

    @Query("SELECT l FROM LoanEntity l LEFT JOIN FETCH l.installments WHERE l.loanReference = :reference")
    Optional<LoanEntity> findWithInstallmentsByReference(@Param("reference") String reference);

    @Query("SELECT l FROM LoanEntity l WHERE l.customerId = :customerId ORDER BY l.createdAt DESC")
    List<LoanEntity> findByCustomerId(@Param("customerId") UUID customerId);

    @Query("""
            SELECT i FROM InstallmentEntity i
            JOIN FETCH i.loan l
            WHERE i.dueDate < :today
              AND i.status IN ('PENDING', 'PARTIAL', 'OVERDUE')
              AND l.status IN ('OPEN', 'OVERDUE')
            ORDER BY i.dueDate ASC
            """)
    List<InstallmentEntity> findPastDueInstallments(@Param("today") LocalDate today);

    @Query("""
            SELECT i FROM InstallmentEntity i
            JOIN FETCH i.loan l
            WHERE i.dueDate = :reminderDate
              AND i.status IN ('PENDING', 'PARTIAL')
              AND l.status IN ('OPEN', 'OVERDUE')
            ORDER BY i.dueDate ASC
            """)
    List<InstallmentEntity> findInstallmentsDueOn(@Param("reminderDate") LocalDate reminderDate);

    @Query("""
            SELECT i FROM InstallmentEntity i
            JOIN FETCH i.loan l
            WHERE i.status IN ('PENDING', 'PARTIAL', 'OVERDUE')
              AND l.status IN ('OPEN', 'OVERDUE')
            ORDER BY i.dueDate ASC
            """)
    List<InstallmentEntity> findActiveInstallments();

    @Query(value = """
            SELECT i.due_date
            FROM installments i
            JOIN loans l ON l.id = i.loan_id
            WHERE l.customer_id = :customerId
              AND l.status IN ('OPEN', 'OVERDUE')
              AND i.status IN ('PENDING', 'PARTIAL')
              AND i.due_date >= CURRENT_DATE
            ORDER BY i.due_date ASC
            LIMIT 1
            """, nativeQuery = true)
    Optional<LocalDate> findNextActiveConsolidatedDueDate(@Param("customerId") UUID customerId);

    @Query("SELECT f FROM FeeLedgerEntity f WHERE f.loanId = :loanId ORDER BY f.createdAt ASC")
    List<FeeLedgerEntity> findFeesByLoanId(@Param("loanId") UUID loanId);

    @Query("SELECT r FROM RepaymentEntity r WHERE r.loanId = :loanId ORDER BY r.paidAt ASC")
    List<RepaymentEntity> findRepaymentsByLoanId(@Param("loanId") UUID loanId);
}
