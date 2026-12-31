package com.ethnicretail.customer;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "customer_loyalty")
public class CustomerLoyalty {

    @Id
    private UUID id;

    @Column(name = "store_id", nullable = false)
    private UUID storeId;

    @Column(name = "customer_id", nullable = false, unique = true)
    private UUID customerId;

    @Column(name = "completed_visits", nullable = false)
    private int completedVisits = 0;

    @Column(name = "total_amount_spent", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmountSpent = BigDecimal.ZERO;

    @Column(name = "total_discount_availed", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalDiscountAvailed = BigDecimal.ZERO;

    @Column(name = "last_visit_date")
    private OffsetDateTime lastVisitDate;

    @Column(name = "tier_label", length = 50)
    private String tierLabel;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getStoreId() { return storeId; }
    public void setStoreId(UUID storeId) { this.storeId = storeId; }
    public UUID getCustomerId() { return customerId; }
    public void setCustomerId(UUID customerId) { this.customerId = customerId; }
    public int getCompletedVisits() { return completedVisits; }
    public void setCompletedVisits(int completedVisits) { this.completedVisits = completedVisits; }
    public BigDecimal getTotalAmountSpent() { return totalAmountSpent; }
    public void setTotalAmountSpent(BigDecimal totalAmountSpent) { this.totalAmountSpent = totalAmountSpent; }
    public BigDecimal getTotalDiscountAvailed() { return totalDiscountAvailed; }
    public void setTotalDiscountAvailed(BigDecimal totalDiscountAvailed) { this.totalDiscountAvailed = totalDiscountAvailed; }
    public OffsetDateTime getLastVisitDate() { return lastVisitDate; }
    public void setLastVisitDate(OffsetDateTime lastVisitDate) { this.lastVisitDate = lastVisitDate; }
    public String getTierLabel() { return tierLabel; }
    public void setTierLabel(String tierLabel) { this.tierLabel = tierLabel; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
