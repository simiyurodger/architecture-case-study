package com.lending.loan.controller;

import com.lending.loan.dto.LoanResponse;
import com.lending.loan.dto.OriginateLoanRequest;
import com.lending.loan.dto.RecordRepaymentRequest;
import com.lending.loan.service.LoanCommandService;
import com.lending.loan.service.LoanQueryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/loans")
@RequiredArgsConstructor
public class LoanController {

    private final LoanCommandService commandService;
    private final LoanQueryService queryService;

    @PostMapping
    public ResponseEntity<LoanResponse> originateLoan(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody OriginateLoanRequest request
    ) {
        LoanResponse created = commandService.originateLoan(request, idempotencyKey);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{loanId}")
    public ResponseEntity<LoanResponse> getLoanById(@PathVariable UUID loanId) {
        return ResponseEntity.ok(queryService.getLoanById(loanId));
    }

    @GetMapping("/reference/{reference}")
    public ResponseEntity<LoanResponse> getLoanByReference(@PathVariable String reference) {
        return ResponseEntity.ok(queryService.getLoanByReference(reference));
    }

    @GetMapping("/customer/{customerId}")
    public ResponseEntity<List<LoanResponse>> getLoansByCustomer(@PathVariable UUID customerId) {
        return ResponseEntity.ok(queryService.getLoansByCustomer(customerId));
    }

    @PostMapping("/{loanId}/repayments")
    public ResponseEntity<LoanResponse> recordRepayment(
            @PathVariable UUID loanId,
            @Valid @RequestBody RecordRepaymentRequest request
    ) {
        return ResponseEntity.ok(commandService.recordRepayment(loanId, request));
    }

    @PostMapping("/{loanId}/cancel")
    public ResponseEntity<LoanResponse> cancelLoan(@PathVariable UUID loanId) {
        return ResponseEntity.ok(commandService.cancelLoan(loanId));
    }

    @PostMapping("/{loanId}/write-off")
    public ResponseEntity<LoanResponse> writeOffLoan(@PathVariable UUID loanId) {
        return ResponseEntity.ok(commandService.writeOffLoan(loanId));
    }
}