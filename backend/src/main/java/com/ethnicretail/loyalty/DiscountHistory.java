package com.ethnicretail.loyalty;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "discount_history")
public class DiscountHistory {

    @Id
    private UUID id;

    @Column(name = "store_id", nullable = false)
    private UUID storeId;

    @Column(name = "sale_id", nullable = false)
    private UUID saleId;

    @Column(name = "customer_id")
    private UUID customerId;

    @Column(name = "loyalty_rule_id")
    private UUID loyaltyRuleId;

    @Column(name = "original_discount_pct", nullable = false, precision = 5, scale = 2)
    private BigDecimal originalDiscountPct = BigDecimal.ZERO;

    @Column(name = "final_discount_pct", nullable = false, precision = 5, scale = 2)
    private BigDecimal finalDiscountPct = BigDecimal.ZERO;

    @Column(name = "discount_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Column(name = "is_manual_override", nullable = false)
    private boolean manualOverride = false;

    @Column(name = "override_reason", columnDefinition = "TEXT")
    private String overrideReason;

    @Column(name = "employee_id")
    private UUID employeeId;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getStoreId() { return storeId; }
    public void setStoreId(UUID storeId) { this.storeId = storeId; }
    public UUID getSaleId() { return saleId; }
    public void setSaleId(UUID saleId) { this.saleId = saleId; }
    public UUID getCustomerId() { return customerId; }
    public void setCustomerId(UUID customerId) { this.customerId = customerId; }
    public UUID getLoyaltyRuleId() { return loyaltyRuleId; }
    public void setLoyaltyRuleId(UUID loyaltyRuleId) { this.loyaltyRuleId = loyaltyRuleId; }
    public BigDecimal getOriginalDiscountPct() { return originalDiscountPct; }
    public void setOriginalDiscountPct(BigDecimal originalDiscountPct) { this.originalDiscountPct = originalDiscountPct; }
    public BigDecimal getFinalDiscountPct() { return finalDiscountPct; }
    public void setFinalDiscountPct(BigDecimal finalDiscountPct) { this.finalDiscountPct = finalDiscountPct; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public void setDiscountAmount(BigDecimal discountAmount) { this.discountAmount = discountAmount; }
    public boolean isManualOverride() { return manualOverride; }
    public void setManualOverride(boolean manualOverride) { this.manualOverride = manualOverride; }
    public String getOverrideReason() { return overrideReason; }
    public void setOverrideReason(String overrideReason) { this.overrideReason = overrideReason; }
    public UUID getEmployeeId() { return employeeId; }
    public void setEmployeeId(UUID employeeId) { this.employeeId = employeeId; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
}
