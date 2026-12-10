package com.lending.customer.controller;

import com.lending.customer.dto.AdjustLimitRequest;
import com.lending.customer.dto.CreateCustomerRequest;
import com.lending.customer.dto.CustomerProfileResponse;
import com.lending.customer.dto.UpdateCustomerRequest;
import com.lending.customer.service.CustomerCommandService;
import com.lending.customer.service.CustomerQueryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/customers")
@RequiredArgsConstructor
public class CustomerController {

    private final CustomerCommandService commandService;
    private final CustomerQueryService queryService;

    @PostMapping
    public ResponseEntity<CustomerProfileResponse> createCustomer(@Valid @RequestBody CreateCustomerRequest request) {
        CustomerProfileResponse created = commandService.createCustomer(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public ResponseEntity<List<CustomerProfileResponse>> listCustomers() {
        return ResponseEntity.ok(queryService.listAllCustomers());
    }

    @GetMapping("/{customerId}")
    public ResponseEntity<CustomerProfileResponse> getCustomer(@PathVariable UUID customerId) {
        return ResponseEntity.ok(queryService.getCustomerById(customerId));
    }

    @PutMapping("/{customerId}")
    public ResponseEntity<CustomerProfileResponse> updateProfile(
            @PathVariable UUID customerId,
            @Valid @RequestBody UpdateCustomerRequest request
    ) {
        return ResponseEntity.ok(commandService.updateProfile(customerId, request));
    }

    @PatchMapping("/{customerId}/limit")
    public ResponseEntity<CustomerProfileResponse> adjustLimit(
            @PathVariable UUID customerId,
            @Valid @RequestBody AdjustLimitRequest request
    ) {
        return ResponseEntity.ok(commandService.adjustMaxLimit(customerId, request));
    }
}
