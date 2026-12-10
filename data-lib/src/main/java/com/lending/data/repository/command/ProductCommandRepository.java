package com.lending.data.repository.command;

import com.lending.data.entity.ProductEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface ProductCommandRepository extends JpaRepository<ProductEntity, UUID> {

    @Modifying
    @Query(value = "UPDATE products SET active = :active, updated_at = NOW() WHERE id = :id", nativeQuery = true)
    int updateActiveStatus(@Param("id") UUID id, @Param("active") boolean active);
}
