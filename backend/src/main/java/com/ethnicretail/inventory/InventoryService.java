package com.ethnicretail.inventory;

import com.ethnicretail.audit.AuditService;
import com.ethnicretail.common.ApiException;
import com.ethnicretail.common.MoneyUtil;
import com.ethnicretail.common.PageResponse;
import com.ethnicretail.inventory.InventoryDtos.*;
import com.ethnicretail.inventory.InventoryMovement.MovementType;
import com.ethnicretail.product.Product;
import com.ethnicretail.product.ProductRepository;
import com.ethnicretail.product.ProductVariant;
import com.ethnicretail.product.ProductVariantRepository;
import com.ethnicretail.security.SecurityUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class InventoryService {

    private final InventoryRepository inventoryRepository;
    private final InventoryMovementRepository movementRepository;
    private final StockBatchRepository stockBatchRepository;
    private final ProductVariantRepository variantRepository;
    private final ProductRepository productRepository;
    private final AuditService auditService;

    public InventoryService(InventoryRepository inventoryRepository,
                            InventoryMovementRepository movementRepository,
                            StockBatchRepository stockBatchRepository,
                            ProductVariantRepository variantRepository,
                            ProductRepository productRepository,
                            AuditService auditService) {
        this.inventoryRepository = inventoryRepository;
        this.movementRepository = movementRepository;
        this.stockBatchRepository = stockBatchRepository;
        this.variantRepository = variantRepository;
        this.productRepository = productRepository;
        this.auditService = auditService;
    }

    @Transactional
    public Inventory initializeInventory(UUID storeId, UUID variantId, int initialStock, int lowStockThreshold, UUID userId) {
        if (initialStock < 0) {
            throw ApiException.badRequest("Initial stock cannot be negative.");
        }
        OffsetDateTime now = OffsetDateTime.now();
        Inventory inv = new Inventory();
        inv.setId(UUID.randomUUID());
        inv.setStoreId(storeId);
        inv.setVariantId(variantId);
        inv.setQuantityOnHand(initialStock);
        inv.setReservedQuantity(0);
        inv.setDamagedQuantity(0);
        inv.setLowStockThreshold(Math.max(0, lowStockThreshold));
        inv.setUpdatedAt(now);
        Inventory saved = inventoryRepository.save(inv);

        if (initialStock > 0) {
            recordMovement(storeId, variantId, null, MovementType.PURCHASE, initialStock, initialStock,
                    "VARIANT_INIT", variantId, "Opening stock on variant creation", userId, now);
        }
        return saved;
    }

    @Transactional(readOnly = true)
    public PageResponse<InventoryItemDto> listInventory(boolean lowStockOnly, String search, int page, int size) {
        UUID storeId = SecurityUtils.currentStoreId();
        String q = (search == null || search.isBlank()) ? null : search.trim();
        Page<Inventory> invPage = inventoryRepository.searchInventory(storeId, lowStockOnly, q, PageRequest.of(page, Math.min(size, 100)));
        return PageResponse.from(mapInventoryPage(invPage));
    }

    @Transactional(readOnly = true)
    public List<InventoryItemDto> listLowStock() {
        UUID storeId = SecurityUtils.currentStoreId();
        List<Inventory> items = inventoryRepository.findLowStock(storeId);
        return enrichInventoryList(items);
    }

    @Transactional(readOnly = true)
    public InventoryItemDto getByVariantId(UUID variantId) {
        UUID storeId = SecurityUtils.currentStoreId();
        Inventory inv = inventoryRepository.findByStoreIdAndVariantId(storeId, variantId)
                .orElseThrow(() -> ApiException.notFound("Inventory record not found for variant " + variantId));
        return enrichInventoryList(List.of(inv)).get(0);
    }

    @Transactional
    public InventoryItemDto adjustStock(StockAdjustmentRequest request) {
        UUID storeId = SecurityUtils.currentStoreId();
        UUID userId = SecurityUtils.currentUserId();
        Inventory saved = applyAdjustmentInternal(storeId, userId, request);
        return enrichInventoryList(List.of(saved)).get(0);
    }

    @Transactional
    public List<InventoryItemDto> bulkAdjustStock(BulkStockAdjustmentRequest request) {
        UUID storeId = SecurityUtils.currentStoreId();
        UUID userId = SecurityUtils.currentUserId();
        List<Inventory> results = new ArrayList<>();
        for (StockAdjustmentRequest item : request.items()) {
            results.add(applyAdjustmentInternal(storeId, userId, item));
        }
        return enrichInventoryList(results);
    }

    private Inventory applyAdjustmentInternal(UUID storeId, UUID userId, StockAdjustmentRequest request) {
        if (request.movementType() == MovementType.SALE || request.movementType() == MovementType.RETURN) {
            throw ApiException.badRequest("SALE and RETURN movements are managed automatically by Billing and Returns.");
        }
        ProductVariant variant = variantRepository.findByIdAndStoreId(request.variantId(), storeId)
                .orElseThrow(() -> ApiException.notFound("Product variant not found: " + request.variantId()));

        Inventory inv = inventoryRepository.findByStoreIdAndVariantIdForUpdate(storeId, variant.getId())
                .orElseThrow(() -> ApiException.notFound("Inventory record not found for variant: " + variant.getId()));

        int oldQty = inv.getQuantityOnHand();
        int delta = request.quantityDelta();
        OffsetDateTime now = OffsetDateTime.now();
        UUID batchId = null;

        if (request.movementType() == MovementType.PURCHASE) {
            if (delta <= 0) {
                throw ApiException.badRequest("PURCHASE stock-in quantityDelta must be positive.");
            }
            if (request.batchNumber() != null && !request.batchNumber().isBlank()) {
                StockBatch batch = new StockBatch();
                batch.setId(UUID.randomUUID());
                batch.setStoreId(storeId);
                batch.setVariantId(variant.getId());
                batch.setBatchNumber(request.batchNumber().trim());
                batch.setSupplierName(request.supplierName());
                batch.setQuantityReceived(delta);
                batch.setQuantityRemaining(delta);
                batch.setUnitCost(request.unitCost() != null ? MoneyUtil.scale(request.unitCost()) : variant.getPurchasePrice());
                batch.setReceivedAt(now);
                batch.setNotes(request.reason());
                batch.setCreatedBy(userId);
                stockBatchRepository.save(batch);
                batchId = batch.getId();
            }
        } else if (request.movementType() == MovementType.DAMAGE) {
            int damagedUnits = delta < 0 ? Math.abs(delta) : delta;
            if (damagedUnits <= 0) {
                throw ApiException.badRequest("DAMAGE quantity must be non-zero.");
            }
            delta = -damagedUnits;
            inv.setDamagedQuantity(inv.getDamagedQuantity() + damagedUnits);
        } else if (request.movementType() == MovementType.TRANSFER) {
            if (delta == 0) {
                throw ApiException.badRequest("TRANSFER quantityDelta cannot be zero.");
            }
        }

        int newQty = oldQty + delta;
        if (newQty < 0) {
            throw ApiException.insufficientStock("Insufficient stock for SKU " + variant.getSku()
                    + ". Available: " + oldQty + ", requested change: " + delta);
        }

        inv.setQuantityOnHand(newQty);
        if (request.lowStockThreshold() != null && request.lowStockThreshold() >= 0) {
            inv.setLowStockThreshold(request.lowStockThreshold());
        }
        inv.setUpdatedAt(now);
        Inventory saved = inventoryRepository.save(inv);

        if (delta != 0) {
            recordMovement(storeId, variant.getId(), batchId, request.movementType(), delta, newQty,
                    "MANUAL_ADJUSTMENT", null, request.reason(), userId, now);
        }

        auditService.log("INVENTORY_ADJUSTED", "INVENTORY", variant.getId().toString(),
                Map.of("sku", variant.getSku(), "quantityOnHand", oldQty),
                Map.of("sku", variant.getSku(), "quantityOnHand", newQty, "type", request.movementType(), "reason", request.reason()));
        return saved;
    }

    @Transactional
    public void deductForSale(UUID storeId, UUID variantId, int quantity, UUID saleId, String invoiceNumber, UUID userId) {
        if (quantity <= 0) {
            throw ApiException.badRequest("Sale quantity must be positive.");
        }
        Inventory inv = inventoryRepository.findByStoreIdAndVariantIdForUpdate(storeId, variantId)
                .orElseThrow(() -> ApiException.notFound("Inventory record missing for variant " + variantId));

        if (inv.getQuantityOnHand() < quantity) {
            ProductVariant variant = variantRepository.findById(variantId).orElse(null);
            String sku = variant != null ? variant.getSku() : variantId.toString();
            throw ApiException.insufficientStock("Insufficient stock for SKU " + sku
                    + ". Available: " + inv.getQuantityOnHand() + ", requested: " + quantity);
        }

        int newQty = inv.getQuantityOnHand() - quantity;
        OffsetDateTime now = OffsetDateTime.now();
        inv.setQuantityOnHand(newQty);
        inv.setUpdatedAt(now);
        inventoryRepository.save(inv);

        recordMovement(storeId, variantId, null, MovementType.SALE, -quantity, newQty,
                "SALE", saleId, "Sale " + invoiceNumber, userId, now);
    }

    @Transactional
    public void restockFromReturnOrCancel(UUID storeId, UUID variantId, int quantity, MovementType movementType,
                                          String refType, UUID refId, String reason, UUID userId) {
        if (quantity <= 0) {
            throw ApiException.badRequest("Restock quantity must be positive.");
        }
        Inventory inv = inventoryRepository.findByStoreIdAndVariantIdForUpdate(storeId, variantId)
                .orElseThrow(() -> ApiException.notFound("Inventory record missing for variant " + variantId));

        int newQty = inv.getQuantityOnHand() + quantity;
        OffsetDateTime now = OffsetDateTime.now();
        inv.setQuantityOnHand(newQty);
        inv.setUpdatedAt(now);
        inventoryRepository.save(inv);

        recordMovement(storeId, variantId, null, movementType, quantity, newQty, refType, refId, reason, userId, now);
    }

    @Transactional
    public void recordDamagedReturn(UUID storeId, UUID variantId, int quantity, UUID returnId, String reason, UUID userId) {
        if (quantity <= 0) {
            return;
        }
        Inventory inv = inventoryRepository.findByStoreIdAndVariantIdForUpdate(storeId, variantId)
                .orElseThrow(() -> ApiException.notFound("Inventory record missing for variant " + variantId));

        OffsetDateTime now = OffsetDateTime.now();
        inv.setDamagedQuantity(inv.getDamagedQuantity() + quantity);
        inv.setUpdatedAt(now);
        inventoryRepository.save(inv);

        // Damaged return does not increase salable quantityOnHand
        recordMovement(storeId, variantId, null, MovementType.DAMAGE, 0, inv.getQuantityOnHand(),
                "RETURN_DAMAGED", returnId, "Damaged return (" + quantity + " units): " + reason, userId, now);
    }

    @Transactional(readOnly = true)
    public PageResponse<InventoryMovementDto> listMovements(UUID variantId, MovementType type, int page, int size) {
        UUID storeId = SecurityUtils.currentStoreId();
        Page<InventoryMovement> movements = movementRepository.searchMovements(storeId, variantId, type, PageRequest.of(page, Math.min(size, 100)));

        Set<UUID> variantIds = movements.getContent().stream().map(InventoryMovement::getVariantId).collect(Collectors.toSet());
        Map<UUID, ProductVariant> variantMap = variantIds.isEmpty() ? Map.of() :
                variantRepository.findAllById(variantIds).stream().collect(Collectors.toMap(ProductVariant::getId, Function.identity()));
        Set<UUID> productIds = variantMap.values().stream().map(ProductVariant::getProductId).collect(Collectors.toSet());
        Map<UUID, Product> productMap = productIds.isEmpty() ? Map.of() :
                productRepository.findAllById(productIds).stream().collect(Collectors.toMap(Product::getId, Function.identity()));

        Page<InventoryMovementDto> dtoPage = movements.map(m -> {
            ProductVariant v = variantMap.get(m.getVariantId());
            Product p = v != null ? productMap.get(v.getProductId()) : null;
            return new InventoryMovementDto(
                    m.getId(),
                    m.getVariantId(),
                    p != null ? p.getName() : "Unknown",
                    v != null ? v.getSku() : "-",
                    m.getMovementType(),
                    m.getQuantityDelta(),
                    m.getBalanceAfter(),
                    m.getReferenceType(),
                    m.getReferenceId(),
                    m.getReason(),
                    m.getCreatedBy(),
                    m.getCreatedAt()
            );
        });
        return PageResponse.from(dtoPage);
    }

    private void recordMovement(UUID storeId, UUID variantId, UUID batchId, MovementType type,
                                int delta, int balanceAfter, String refType, UUID refId,
                                String reason, UUID userId, OffsetDateTime now) {
        InventoryMovement m = new InventoryMovement();
        m.setId(UUID.randomUUID());
        m.setStoreId(storeId);
        m.setVariantId(variantId);
        m.setBatchId(batchId);
        m.setMovementType(type);
        m.setQuantityDelta(delta);
        m.setBalanceAfter(balanceAfter);
        m.setReferenceType(refType);
        m.setReferenceId(refId);
        m.setReason(reason);
        m.setCreatedBy(userId);
        m.setCreatedAt(now);
        movementRepository.save(m);
    }

    private Page<InventoryItemDto> mapInventoryPage(Page<Inventory> invPage) {
        List<InventoryItemDto> dtos = enrichInventoryList(invPage.getContent());
        Map<UUID, InventoryItemDto> map = dtos.stream().collect(Collectors.toMap(InventoryItemDto::id, Function.identity()));
        return invPage.map(inv -> map.get(inv.getId()));
    }

    private List<InventoryItemDto> enrichInventoryList(List<Inventory> items) {
        if (items.isEmpty()) {
            return List.of();
        }
        Set<UUID> variantIds = items.stream().map(Inventory::getVariantId).collect(Collectors.toSet());
        Map<UUID, ProductVariant> variantMap = variantRepository.findAllById(variantIds).stream()
                .collect(Collectors.toMap(ProductVariant::getId, Function.identity()));
        Set<UUID> productIds = variantMap.values().stream().map(ProductVariant::getProductId).collect(Collectors.toSet());
        Map<UUID, Product> productMap = productRepository.findAllById(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));

        return items.stream().map(inv -> {
            ProductVariant v = variantMap.get(inv.getVariantId());
            Product p = v != null ? productMap.get(v.getProductId()) : null;
            return new InventoryItemDto(
                    inv.getId(),
                    inv.getVariantId(),
                    v != null ? v.getProductId() : null,
                    p != null ? p.getName() : "Unknown",
                    v != null ? v.getSku() : "-",
                    v != null ? v.getColour() : null,
                    v != null ? v.getSize() : null,
                    v != null ? v.getSellingPrice() : BigDecimal.ZERO,
                    inv.getQuantityOnHand(),
                    inv.getReservedQuantity(),
                    inv.getDamagedQuantity(),
                    inv.getLowStockThreshold(),
                    inv.getQuantityOnHand() <= inv.getLowStockThreshold(),
                    inv.getUpdatedAt()
            );
        }).toList();
    }
}
