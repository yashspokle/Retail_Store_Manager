package com.ethnicretail.returns;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "sales_return_items")
public class SalesReturnItem {

    public enum StockCondition {
        RESALABLE,
        DAMAGED
    }

    @Id
    private UUID id;

    @Column(name = "return_id", nullable = false)
    private UUID returnId;

    @Column(name = "sale_item_id", nullable = false)
    private UUID saleItemId;

    @Column(name = "variant_id")
    private UUID variantId;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "unit_refund_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitRefundAmount;

    @Column(name = "total_refund_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalRefundAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "stock_condition", nullable = false, length = 20)
    private StockCondition stockCondition;

    @Column(nullable = false)
    private boolean inspected = true;

    @Column(columnDefinition = "TEXT")
    private String notes;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getReturnId() { return returnId; }
    public void setReturnId(UUID returnId) { this.returnId = returnId; }
    public UUID getSaleItemId() { return saleItemId; }
    public void setSaleItemId(UUID saleItemId) { this.saleItemId = saleItemId; }
    public UUID getVariantId() { return variantId; }
    public void setVariantId(UUID variantId) { this.variantId = variantId; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public BigDecimal getUnitRefundAmount() { return unitRefundAmount; }
    public void setUnitRefundAmount(BigDecimal unitRefundAmount) { this.unitRefundAmount = unitRefundAmount; }
    public BigDecimal getTotalRefundAmount() { return totalRefundAmount; }
    public void setTotalRefundAmount(BigDecimal totalRefundAmount) { this.totalRefundAmount = totalRefundAmount; }
    public StockCondition getStockCondition() { return stockCondition; }
    public void setStockCondition(StockCondition stockCondition) { this.stockCondition = stockCondition; }
    public boolean isInspected() { return inspected; }
    public void setInspected(boolean inspected) { this.inspected = inspected; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
