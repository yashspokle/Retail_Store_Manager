package com.ethnicretail.inventory;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface InventoryMovementRepository extends JpaRepository<InventoryMovement, UUID> {

    @Query("""
            SELECT m FROM InventoryMovement m
            WHERE m.storeId = :storeId
              AND (:variantId IS NULL OR m.variantId = :variantId)
              AND (:type IS NULL OR m.movementType = :type)
            ORDER BY m.createdAt DESC
            """)
    Page<InventoryMovement> searchMovements(
            @Param("storeId") UUID storeId,
            @Param("variantId") UUID variantId,
            @Param("type") InventoryMovement.MovementType type,
            Pageable pageable
    );
}
