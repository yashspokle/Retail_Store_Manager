package com.ethnicretail.returns;

import com.ethnicretail.audit.AuditService;
import com.ethnicretail.billing.Sale;
import com.ethnicretail.billing.Sale.SaleStatus;
import com.ethnicretail.billing.SaleItem;
import com.ethnicretail.billing.SaleItemRepository;
import com.ethnicretail.billing.SaleRepository;
import com.ethnicretail.common.ApiException;
import com.ethnicretail.common.MoneyUtil;
import com.ethnicretail.common.PageResponse;
import com.ethnicretail.inventory.InventoryMovement.MovementType;
import com.ethnicretail.inventory.InventoryService;
import com.ethnicretail.returns.ReturnDtos.*;
import com.ethnicretail.returns.SalesReturn.RefundStatus;
import com.ethnicretail.returns.SalesReturnItem.StockCondition;
import com.ethnicretail.security.SecurityUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ReturnService {

    private final SalesReturnRepository returnRepository;
    private final SalesReturnItemRepository returnItemRepository;
    private final SaleRepository saleRepository;
    private final SaleItemRepository saleItemRepository;
    private final InventoryService inventoryService;
    private final AuditService auditService;

    public ReturnService(SalesReturnRepository returnRepository,
                         SalesReturnItemRepository returnItemRepository,
                         SaleRepository saleRepository,
                         SaleItemRepository saleItemRepository,
                         InventoryService inventoryService,
                         AuditService auditService) {
        this.returnRepository = returnRepository;
        this.returnItemRepository = returnItemRepository;
        this.saleRepository = saleRepository;
        this.saleItemRepository = saleItemRepository;
        this.inventoryService = inventoryService;
        this.auditService = auditService;
    }

    @Transactional
    public SalesReturnDto processReturn(CreateReturnRequest request) {
        UUID storeId = SecurityUtils.currentStoreId();
        UUID userId = SecurityUtils.currentUserId();

        Sale sale = saleRepository.findByIdAndStoreId(request.originalSaleId(), storeId)
                .orElseThrow(() -> ApiException.notFound("Original sale not found"));

        if (sale.getStatus() != SaleStatus.COMPLETED && sale.getStatus() != SaleStatus.PARTIALLY_RETURNED) {
            throw ApiException.conflict("Returns can only be processed for COMPLETED or PARTIALLY_RETURNED invoices.");
        }

        List<SaleItem> saleItems = saleItemRepository.findBySaleId(sale.getId());
        Map<UUID, SaleItem> saleItemMap = saleItems.stream()
                .collect(Collectors.toMap(SaleItem::getId, Function.identity()));

        OffsetDateTime now = OffsetDateTime.now();
        UUID returnId = UUID.randomUUID();
        String returnNumber = "RET-" + Long.toString(Math.abs(UUID.randomUUID().getMostSignificantBits()), 36)
                .toUpperCase().substring(0, 7);

        BigDecimal totalRefund = MoneyUtil.ZERO;
        List<SalesReturnItem> savedItems = new ArrayList<>();

        for (ReturnItemRequest itemReq : request.items()) {
            SaleItem origItem = saleItemMap.get(itemReq.saleItemId());
            if (origItem == null) {
                throw ApiException.badRequest("Sale item does not belong to original invoice: " + itemReq.saleItemId());
            }

            int alreadyReturned = returnItemRepository.sumReturnedQuantityForSaleItem(origItem.getId());
            int remainingQty = origItem.getQuantity() - alreadyReturned;
            if (itemReq.quantity() > remainingQty) {
                throw ApiException.badRequest("Return quantity (" + itemReq.quantity() + ") exceeds remaining returnable quantity ("
                        + remainingQty + ") for SKU " + origItem.getSkuSnapshot());
            }

            BigDecimal unitRefund = origItem.getLineTotal()
                    .divide(BigDecimal.valueOf(origItem.getQuantity()), 2, RoundingMode.HALF_UP);
            BigDecimal lineRefund = MoneyUtil.scale(unitRefund.multiply(BigDecimal.valueOf(itemReq.quantity())));
            totalRefund = totalRefund.add(lineRefund);

            SalesReturnItem ri = new SalesReturnItem();
            ri.setId(UUID.randomUUID());
            ri.setReturnId(returnId);
            ri.setSaleItemId(origItem.getId());
            ri.setVariantId(origItem.getVariantId());
            ri.setQuantity(itemReq.quantity());
            ri.setUnitRefundAmount(unitRefund);
            ri.setTotalRefundAmount(lineRefund);
            ri.setStockCondition(itemReq.stockCondition());
            ri.setInspected(itemReq.inspected());
            ri.setNotes(itemReq.notes());
            savedItems.add(ri);

            // Only increase salable inventory for catalog variants if physically inspected and marked RESALABLE
            if (origItem.getVariantId() != null) {
                if (itemReq.stockCondition() == StockCondition.RESALABLE && itemReq.inspected()) {
                    inventoryService.restockFromReturnOrCancel(
                            storeId, origItem.getVariantId(), itemReq.quantity(),
                            MovementType.RETURN, "SALES_RETURN", returnId,
                            "Return " + returnNumber + ": " + request.reason(), userId
                    );
                } else {
                    inventoryService.recordDamagedReturn(
                            storeId, origItem.getVariantId(), itemReq.quantity(),
                            returnId, request.reason(), userId
                    );
                }
            }
        }

        SalesReturn sr = new SalesReturn();
        sr.setId(returnId);
        sr.setStoreId(storeId);
        sr.setOriginalSaleId(sale.getId());
        sr.setReturnNumber(returnNumber);
        sr.setCustomerId(sale.getCustomerId());
        sr.setProcessedBy(userId);
        sr.setTotalRefundAmount(MoneyUtil.scale(totalRefund));
        sr.setRefundMethod(request.refundMethod());
        sr.setRefundStatus(RefundStatus.REFUNDED);
        sr.setReason(request.reason().trim());
        sr.setCreatedAt(now);

        returnRepository.save(sr);
        returnItemRepository.saveAll(savedItems);

        // Determine if entire original sale is now returned
        boolean allReturned = true;
        for (SaleItem si : saleItems) {
            int retQty = returnItemRepository.sumReturnedQuantityForSaleItem(si.getId());
            if (retQty < si.getQuantity()) {
                allReturned = false;
                break;
            }
        }
        sale.setStatus(allReturned ? SaleStatus.RETURNED : SaleStatus.PARTIALLY_RETURNED);
        sale.setUpdatedAt(now);
        saleRepository.save(sale);

        auditService.log("RETURN_PROCESSED", "SALES_RETURN", sr.getId().toString(),
                Map.of("originalInvoice", sale.getInvoiceNumber()),
                Map.of("returnNumber", sr.getReturnNumber(), "refundAmount", sr.getTotalRefundAmount(), "refundMethod", sr.getRefundMethod()));

        return toDto(sr, sale, saleItemMap, savedItems);
    }

    @Transactional(readOnly = true)
    public PageResponse<SalesReturnDto> listReturns(int page, int size) {
        UUID storeId = SecurityUtils.currentStoreId();
        Page<SalesReturn> pageRes = returnRepository.findByStoreIdOrderByCreatedAtDesc(storeId, PageRequest.of(page, Math.min(size, 100)));
        return PageResponse.from(pageRes.map(sr -> {
            Sale sale = saleRepository.findById(sr.getOriginalSaleId()).orElse(null);
            Map<UUID, SaleItem> itemMap = sale != null
                    ? saleItemRepository.findBySaleId(sale.getId()).stream().collect(Collectors.toMap(SaleItem::getId, Function.identity()))
                    : Map.of();
            List<SalesReturnItem> items = returnItemRepository.findByReturnId(sr.getId());
            return toDto(sr, sale, itemMap, items);
        }));
    }

    @Transactional(readOnly = true)
    public SalesReturnDto getReturn(UUID id) {
        UUID storeId = SecurityUtils.currentStoreId();
        SalesReturn sr = returnRepository.findByIdAndStoreId(id, storeId)
                .orElseThrow(() -> ApiException.notFound("Return record not found"));
        Sale sale = saleRepository.findById(sr.getOriginalSaleId()).orElse(null);
        Map<UUID, SaleItem> itemMap = sale != null
                ? saleItemRepository.findBySaleId(sale.getId()).stream().collect(Collectors.toMap(SaleItem::getId, Function.identity()))
                : Map.of();
        return toDto(sr, sale, itemMap, returnItemRepository.findByReturnId(sr.getId()));
    }

    private SalesReturnDto toDto(SalesReturn sr, Sale sale, Map<UUID, SaleItem> saleItemMap, List<SalesReturnItem> items) {
        List<ReturnItemDto> itemDtos = items.stream().map(ri -> {
            SaleItem orig = saleItemMap.get(ri.getSaleItemId());
            return new ReturnItemDto(
                    ri.getId(),
                    ri.getSaleItemId(),
                    ri.getVariantId(),
                    orig != null ? orig.getProductNameSnapshot() : "",
                    orig != null ? orig.getSkuSnapshot() : "",
                    ri.getQuantity(),
                    ri.getUnitRefundAmount(),
                    ri.getTotalRefundAmount(),
                    ri.getStockCondition(),
                    ri.isInspected(),
                    ri.getNotes()
            );
        }).toList();

        return new SalesReturnDto(
                sr.getId(),
                sr.getOriginalSaleId(),
                sale != null ? sale.getInvoiceNumber() : "",
                sr.getReturnNumber(),
                sr.getCustomerId(),
                sr.getProcessedBy(),
                sr.getTotalRefundAmount(),
                sr.getRefundMethod(),
                sr.getRefundStatus(),
                sr.getReason(),
                sr.getCreatedAt(),
                itemDtos
        );
    }
}
