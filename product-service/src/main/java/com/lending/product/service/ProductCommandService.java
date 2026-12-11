package com.lending.product.service;

import com.lending.common.exception.BusinessException;
import com.lending.common.exception.ResourceNotFoundException;
import com.lending.common.audit.AuditOperation;
import com.lending.data.entity.ProductEntity;
import com.lending.data.entity.ProductFeeEntity;
import com.lending.data.repository.command.ProductCommandRepository;
import com.lending.data.repository.query.ProductQueryRepository;
import com.lending.product.config.RedisCacheConfig;
import com.lending.product.dto.CreateProductRequest;
import com.lending.product.dto.LoanProductResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductCommandService {

    private final ProductCommandRepository productCommandRepository;
    private final ProductQueryRepository productQueryRepository;

    @Transactional
    @AuditOperation(operation = "CREATE_PRODUCT", entityType = "PRODUCT")
    @CacheEvict(value = RedisCacheConfig.CACHE_ACTIVE_PRODUCTS, allEntries = true)
    public LoanProductResponse createProduct(CreateProductRequest req) {
        if (req.minAmount().compareTo(req.maxAmount()) > 0) {
            throw BusinessException.unprocessable("INVALID_AMOUNT_RANGE", "minAmount cannot exceed maxAmount");
        }
        String normalizedCode = req.code().trim().toUpperCase();
        if (productQueryRepository.findWithFeesByCode(normalizedCode).isPresent()) {
            throw BusinessException.conflict("DUPLICATE_PRODUCT_CODE", "Product code already exists: " + normalizedCode);
        }

        ProductEntity product = ProductEntity.builder()
                .code(normalizedCode)
                .name(req.name())
                .description(req.description())
                .currency(req.currency() != null ? req.currency().toUpperCase() : "KES")
                .minAmount(req.minAmount())
                .maxAmount(req.maxAmount())
                .tenureValue(req.tenureValue())
                .tenureUnit(req.tenureUnit())
                .defaultStructure(req.defaultStructure())
                .installmentCount(req.installmentCount() != null ? req.installmentCount() : 1)
                .gracePeriodDays(req.gracePeriodDays() != null ? req.gracePeriodDays() : 0)
                .writeOffDays(req.writeOffDays() != null ? req.writeOffDays() : 90)
                .active(true)
                .build();

        if (req.fees() != null && !req.fees().isEmpty()) {
            List<ProductFeeEntity> feeEntities = new ArrayList<>();
            for (var f : req.fees()) {
                feeEntities.add(ProductFeeEntity.builder()
                        .product(product)
                        .feeType(f.feeType())
                        .calculationType(f.calculationType())
                        .amount(f.amount())
                        .applicationTiming(f.applicationTiming())
                        .daysAfterDue(f.daysAfterDue() != null ? f.daysAfterDue() : 0)
                        .build());
            }
            product.setFees(feeEntities);
        }

        ProductEntity saved = productCommandRepository.save(product);
        log.info("Created loan product code={} id={}", saved.getCode(), saved.getId());
        return LoanProductResponse.from(saved);
    }

    @Transactional
    @AuditOperation(operation = "UPDATE_PRODUCT_STATUS", entityType = "PRODUCT")
    @Caching(evict = {
            @CacheEvict(value = RedisCacheConfig.CACHE_ACTIVE_PRODUCTS, allEntries = true),
            @CacheEvict(value = RedisCacheConfig.CACHE_PRODUCT_BY_ID, key = "#productId")
    })
    public LoanProductResponse setProductActiveStatus(UUID productId, boolean active) {
        ProductEntity product = productCommandRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", productId));

        product.setActive(active);
        product.setUpdatedAt(Instant.now());
        ProductEntity saved = productCommandRepository.save(product);
        log.info("Updated productId={} active={}", productId, active);
        return LoanProductResponse.from(saved);
    }
}
