package com.ethnicretail.product;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductVariantRepository extends JpaRepository<ProductVariant, UUID> {
    List<ProductVariant> findByProductIdAndDeletedAtIsNullOrderByCreatedAtAsc(UUID productId);
    List<ProductVariant> findByProductIdInAndDeletedAtIsNull(List<UUID> productIds);
    Optional<ProductVariant> findByIdAndStoreId(UUID id, UUID storeId);
    boolean existsByStoreIdAndSkuIgnoreCase(UUID storeId, String sku);
    Optional<ProductVariant> findByStoreIdAndSkuIgnoreCase(UUID storeId, String sku);

    @Query("""
            SELECT v FROM ProductVariant v
            JOIN Product p ON p.id = v.productId
            WHERE v.storeId = :storeId
              AND v.deletedAt IS NULL AND p.deletedAt IS NULL
              AND v.active = true AND p.active = true
              AND (LOWER(v.sku) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(p.name) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(COALESCE(v.colour, '')) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(COALESCE(v.designCode, '')) LIKE LOWER(CONCAT('%', :q, '%')))
            ORDER BY p.name ASC, v.sku ASC
            """)
    List<ProductVariant> searchActiveVariantsForPos(
            @Param("storeId") UUID storeId,
            @Param("q") String query,
            Pageable pageable
    );
}
