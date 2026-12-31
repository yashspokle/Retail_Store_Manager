package com.ethnicretail.inventory;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class InventoryDtos {

    private InventoryDtos() {}

    public record InventoryItemDto(
            UUID id,
            UUID variantId,
            UUID productId,
            String productName,
            String sku,
            String colour,
            String size,
            BigDecimal sellingPrice,
            int quantityOnHand,
            int reservedQuantity,
            int damagedQuantity,
            int lowStockThreshold,
            boolean lowStock,
            OffsetDateTime updatedAt
    ) {}

    public record StockAdjustmentRequest(
            @NotNull UUID variantId,
            @NotNull InventoryMovement.MovementType movementType,
            int quantityDelta,
            Integer lowStockThreshold,
            @NotBlank String reason,
            String batchNumber,
            String supplierName,
            BigDecimal unitCost
    ) {}

    public record BulkStockAdjustmentRequest(
            @NotEmpty @Valid List<StockAdjustmentRequest> items
    ) {}

    public record InventoryMovementDto(
            UUID id,
            UUID variantId,
            String productName,
            String sku,
            InventoryMovement.MovementType movementType,
            int quantityDelta,
            int balanceAfter,
            String referenceType,
            UUID referenceId,
            String reason,
            UUID createdBy,
            OffsetDateTime createdAt
    ) {}
}
