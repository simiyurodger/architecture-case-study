package com.lending.product.controller;

import com.lending.product.dto.CreateProductRequest;
import com.lending.product.dto.LoanProductResponse;
import com.lending.product.service.ProductCommandService;
import com.lending.product.service.ProductQueryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductCommandService commandService;
    private final ProductQueryService queryService;

    @PostMapping
    public ResponseEntity<LoanProductResponse> createProduct(@Valid @RequestBody CreateProductRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(commandService.createProduct(request));
    }

    @GetMapping
    public ResponseEntity<List<LoanProductResponse>> getActiveProducts() {
        return ResponseEntity.ok(queryService.getAllActiveProducts());
    }

    @GetMapping("/{productId}")
    public ResponseEntity<LoanProductResponse> getProductById(@PathVariable UUID productId) {
        return ResponseEntity.ok(queryService.getProductById(productId));
    }

    @PatchMapping("/{productId}/status")
    public ResponseEntity<LoanProductResponse> toggleProductStatus(
            @PathVariable UUID productId,
            @RequestParam boolean active
    ) {
        return ResponseEntity.ok(commandService.setProductActiveStatus(productId, active));
    }
}
