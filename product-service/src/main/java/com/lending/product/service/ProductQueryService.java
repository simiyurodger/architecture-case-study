package com.lending.product.service;

import com.lending.common.exception.ResourceNotFoundException;
import com.lending.data.repository.query.ProductQueryRepository;
import com.lending.product.config.RedisCacheConfig;
import com.lending.product.dto.LoanProductResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductQueryService {

    private final ProductQueryRepository productQueryRepository;

    @Cacheable(value = RedisCacheConfig.CACHE_ACTIVE_PRODUCTS, key = "'all'")
    public List<LoanProductResponse> getAllActiveProducts() {
        log.info("Cache miss for active products — querying PostgreSQL");
        return productQueryRepository.findAllActiveWithFees().stream()
                .map(LoanProductResponse::from)
                .toList();
    }

    @Cacheable(value = RedisCacheConfig.CACHE_PRODUCT_BY_ID, key = "#productId")
    public LoanProductResponse getProductById(UUID productId) {
        log.info("Cache miss for productId={} — querying PostgreSQL", productId);
        return productQueryRepository.findActiveWithFeesById(productId)
                .map(LoanProductResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Product", productId));
    }
}
