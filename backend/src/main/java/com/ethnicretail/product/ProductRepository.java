package com.ethnicretail.product;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface ProductRepository extends JpaRepository<Product, UUID> {

    Optional<Product> findByIdAndStoreId(UUID id, UUID storeId);

    @Query("""
            SELECT p FROM Product p
            WHERE p.storeId = :storeId
              AND p.deletedAt IS NULL
              AND (:categoryId IS NULL OR p.categoryId = :categoryId)
              AND (:activeOnly = false OR p.active = true)
              AND (:search IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(COALESCE(p.brand, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(COALESCE(p.fabric, '')) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY p.updatedAt DESC
            """)
    Page<Product> searchProducts(
            @Param("storeId") UUID storeId,
            @Param("categoryId") UUID categoryId,
            @Param("activeOnly") boolean activeOnly,
            @Param("search") String search,
            Pageable pageable
    );
}
