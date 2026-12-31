package com.ethnicretail.inventory;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InventoryRepository extends JpaRepository<Inventory, UUID> {

    Optional<Inventory> findByStoreIdAndVariantId(UUID storeId, UUID variantId);

    List<Inventory> findByStoreIdAndVariantIdIn(UUID storeId, List<UUID> variantIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM Inventory i WHERE i.storeId = :storeId AND i.variantId = :variantId")
    Optional<Inventory> findByStoreIdAndVariantIdForUpdate(@Param("storeId") UUID storeId,
                                                           @Param("variantId") UUID variantId);

    @Query("""
            SELECT i FROM Inventory i
            JOIN ProductVariant v ON v.id = i.variantId
            JOIN Product p ON p.id = v.productId
            WHERE i.storeId = :storeId
              AND v.deletedAt IS NULL AND p.deletedAt IS NULL
              AND (:lowStockOnly = false OR i.quantityOnHand <= i.lowStockThreshold)
              AND (:search IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(v.sku) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(COALESCE(v.colour, '')) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY i.quantityOnHand ASC, p.name ASC
            """)
    Page<Inventory> searchInventory(
            @Param("storeId") UUID storeId,
            @Param("lowStockOnly") boolean lowStockOnly,
            @Param("search") String search,
            Pageable pageable
    );

    @Query("""
            SELECT i FROM Inventory i
            JOIN ProductVariant v ON v.id = i.variantId
            JOIN Product p ON p.id = v.productId
            WHERE i.storeId = :storeId
              AND v.deletedAt IS NULL AND p.deletedAt IS NULL
              AND v.active = true AND p.active = true
              AND i.quantityOnHand <= i.lowStockThreshold
            ORDER BY i.quantityOnHand ASC
            """)
    List<Inventory> findLowStock(@Param("storeId") UUID storeId);
}
