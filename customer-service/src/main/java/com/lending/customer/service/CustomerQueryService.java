package com.lending.customer.service;

import com.lending.common.exception.ResourceNotFoundException;
import com.lending.customer.dto.CustomerProfileResponse;
import com.lending.data.repository.query.CustomerQueryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CustomerQueryService {

    private final CustomerQueryRepository customerQueryRepository;

    public CustomerProfileResponse getCustomerById(UUID customerId) {
        return customerQueryRepository.findWithLimitById(customerId)
                .map(CustomerProfileResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Customer", customerId));
    }

    public List<CustomerProfileResponse> listAllCustomers() {
        return customerQueryRepository.findAllWithLimits().stream()
                .map(CustomerProfileResponse::from)
                .toList();
    }
}
