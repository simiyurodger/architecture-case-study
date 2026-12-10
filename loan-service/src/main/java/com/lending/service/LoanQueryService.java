package com.lending.loan.service;

import com.lending.common.exception.ResourceNotFoundException;
import com.lending.data.repository.query.LoanQueryRepository;
import com.lending.loan.dto.LoanResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LoanQueryService {

    private final LoanQueryRepository loanQueryRepository;

    public LoanResponse getLoanById(UUID loanId) {
        return loanQueryRepository.findWithInstallmentsById(loanId)
                .map(LoanResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Loan", loanId));
    }

    public LoanResponse getLoanByReference(String reference) {
        return loanQueryRepository.findWithInstallmentsByReference(reference)
                .map(LoanResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Loan", reference));
    }

    public List<LoanResponse> getLoansByCustomer(UUID customerId) {
        return loanQueryRepository.findByCustomerId(customerId).stream()
                .map(LoanResponse::from)
                .toList();
    }
}
