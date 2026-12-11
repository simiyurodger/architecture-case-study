package com.lending.customer.service;

import com.lending.common.exception.BusinessException;
import com.lending.common.exception.ResourceNotFoundException;
import com.lending.common.audit.AuditOperation;
import com.lending.customer.dto.AdjustLimitRequest;
import com.lending.customer.dto.CreateCustomerRequest;
import com.lending.customer.dto.CustomerProfileResponse;
import com.lending.customer.dto.UpdateCustomerRequest;
import com.lending.data.entity.CustomerEntity;
import com.lending.data.entity.CustomerLoanLimitEntity;
import com.lending.data.enums.DomainEnums.Channel;
import com.lending.data.repository.command.CustomerCommandRepository;
import com.lending.data.repository.query.CustomerQueryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class CustomerCommandService {

    private final CustomerCommandRepository customerCommandRepository;
    private final CustomerQueryRepository customerQueryRepository;
    @Transactional
    @AuditOperation(operation = "CREATE_CUSTOMER", entityType = "CUSTOMER")
    public CustomerProfileResponse createCustomer(CreateCustomerRequest req) {
        if (customerQueryRepository.existsByEmailOrPhoneNumber(req.email(), req.phoneNumber())) {
            throw BusinessException.conflict(
                    "DUPLICATE_CUSTOMER",
                    "A customer with the provided email or phone number already exists"
            );
        }

        CustomerEntity customer = CustomerEntity.builder()
                .fullName(req.fullName())
                .email(req.email())
                .phoneNumber(req.phoneNumber())
                .segment(req.segment() != null ? req.segment() : "STANDARD")
                .creditScore(req.creditScore() != null ? req.creditScore() : 600)
                .consolidatedBillingDay(req.consolidatedBillingDay())
                .preferredChannel(req.preferredChannel() != null ? req.preferredChannel() : Channel.SMS)
                .build();

        CustomerLoanLimitEntity limit = CustomerLoanLimitEntity.builder()
                .customer(customer)
                .maxLimit(req.initialMaxLimit())
                .utilizedLimit(BigDecimal.ZERO)
                .currency(req.currency() != null ? req.currency().toUpperCase() : "KES")
                .build();

        customer.setLoanLimit(limit);
        CustomerEntity saved = customerCommandRepository.save(customer);
        log.info("Created customer id={} segment={} maxLimit={}", saved.getId(), saved.getSegment(), limit.getMaxLimit());
        return CustomerProfileResponse.from(saved);
    }

    @Transactional
    @AuditOperation(operation = "UPDATE_CUSTOMER", entityType = "CUSTOMER")
    public CustomerProfileResponse updateProfile(UUID customerId, UpdateCustomerRequest req) {
        CustomerEntity customer = customerQueryRepository.findWithLimitById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer", customerId));

        customer.setFullName(req.fullName());
        customer.setPhoneNumber(req.phoneNumber());
        if (req.segment() != null) {
            customer.setSegment(req.segment());
        }
        if (req.creditScore() != null) {
            customer.setCreditScore(req.creditScore());
        }
        customer.setConsolidatedBillingDay(req.consolidatedBillingDay());
        if (req.preferredChannel() != null) {
            customer.setPreferredChannel(req.preferredChannel());
        }
        customer.setUpdatedAt(Instant.now());

        CustomerEntity saved = customerCommandRepository.save(customer);
        return CustomerProfileResponse.from(saved);
    }

    @Transactional
    @AuditOperation(operation = "ADJUST_LOAN_LIMIT", entityType = "CUSTOMER")
    public CustomerProfileResponse adjustMaxLimit(UUID customerId, AdjustLimitRequest req) {
        CustomerEntity customer = customerQueryRepository.findWithLimitById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer", customerId));

        CustomerLoanLimitEntity limit = customer.getLoanLimit();
        if (limit == null) {
            throw BusinessException.unprocessable("MISSING_LIMIT_RECORD", "Customer has no active loan limit record");
        }
        if (req.newMaxLimit().compareTo(limit.getUtilizedLimit()) < 0) {
            throw BusinessException.unprocessable(
                    "LIMIT_BELOW_UTILIZED",
                    "New max limit (" + req.newMaxLimit() + ") cannot be lower than currently utilized limit (" + limit.getUtilizedLimit() + ")"
            );
        }

        limit.setMaxLimit(req.newMaxLimit());
        limit.setUpdatedAt(Instant.now());
        customer.setUpdatedAt(Instant.now());

        CustomerEntity saved = customerCommandRepository.save(customer);
        log.info("Adjusted max limit for customerId={} to {}", customerId, req.newMaxLimit());
        return CustomerProfileResponse.from(saved);
    }

    @Transactional
    public void recordLimitUtilization(UUID customerId, BigDecimal disbursedPrincipal) {
        CustomerEntity customer = customerQueryRepository.findWithLimitById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer", customerId));

        CustomerLoanLimitEntity limit = customer.getLoanLimit();
        if (limit != null) {
            limit.setUtilizedLimit(limit.getUtilizedLimit().add(disbursedPrincipal));
            limit.setUpdatedAt(Instant.now());
            customerCommandRepository.save(customer);
            log.info("Increased utilized limit for customerId={} by {} -> utilized={}",
                    customerId, disbursedPrincipal, limit.getUtilizedLimit());
        }
    }

    @Transactional
    public void releaseLimitUtilization(UUID customerId, BigDecimal repaidAmount) {
        CustomerEntity customer = customerQueryRepository.findWithLimitById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer", customerId));

        CustomerLoanLimitEntity limit = customer.getLoanLimit();
        if (limit != null) {
            BigDecimal updated = limit.getUtilizedLimit().subtract(repaidAmount).max(BigDecimal.ZERO);
            limit.setUtilizedLimit(updated);
            limit.setUpdatedAt(Instant.now());
            customerCommandRepository.save(customer);
            log.info("Released utilized limit for customerId={} by {} -> utilized={}",
                    customerId, repaidAmount, limit.getUtilizedLimit());
        }
    }
}
