package com.lending.data.repository.query;

import com.lending.data.entity.ProductEntity;
import com.lending.data.repository.ReadOnlyRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Transactional(readOnly = true)
public interface ProductQueryRepository extends ReadOnlyRepository<ProductEntity, UUID> {

    @Query("SELECT DISTINCT p FROM ProductEntity p LEFT JOIN FETCH p.fees WHERE p.id = :id AND p.active = true")
    Optional<ProductEntity> findActiveWithFeesById(@Param("id") UUID id);

    @Query("SELECT DISTINCT p FROM ProductEntity p LEFT JOIN FETCH p.fees WHERE p.code = :code")
    Optional<ProductEntity> findWithFeesByCode(@Param("code") String code);

    @Query("SELECT DISTINCT p FROM ProductEntity p LEFT JOIN FETCH p.fees WHERE p.active = true ORDER BY p.createdAt DESC")
    List<ProductEntity> findAllActiveWithFees();
}
