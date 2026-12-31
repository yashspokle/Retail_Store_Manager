package com.ethnicretail.inventory;

import com.ethnicretail.common.PageResponse;
import com.ethnicretail.inventory.InventoryDtos.*;
import com.ethnicretail.inventory.InventoryMovement.MovementType;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/inventory")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @GetMapping
    public PageResponse<InventoryItemDto> listInventory(
            @RequestParam(defaultValue = "false") boolean lowStockOnly,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size
    ) {
        return inventoryService.listInventory(lowStockOnly, search, page, size);
    }

    @GetMapping("/low-stock")
    public List<InventoryItemDto> lowStock() {
        return inventoryService.listLowStock();
    }

    @GetMapping("/{variantId}")
    public InventoryItemDto getByVariant(@PathVariable UUID variantId) {
        return inventoryService.getByVariantId(variantId);
    }

    @PostMapping("/adjustments")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
    public InventoryItemDto adjustStock(@Valid @RequestBody StockAdjustmentRequest request) {
        return inventoryService.adjustStock(request);
    }

    @PostMapping("/bulk")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
    public List<InventoryItemDto> bulkAdjustStock(@Valid @RequestBody BulkStockAdjustmentRequest request) {
        return inventoryService.bulkAdjustStock(request);
    }

    @GetMapping("/movements")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
    public PageResponse<InventoryMovementDto> listMovements(
            @RequestParam(required = false) UUID variantId,
            @RequestParam(required = false) MovementType type,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size
    ) {
        return inventoryService.listMovements(variantId, type, page, size);
    }
}
