package com.ethnicretail.reporting;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "daily_sales_summary")
public class DailySalesSummary {

    @Id
    private UUID id;

    @Column(name = "store_id", nullable = false)
    private UUID storeId;

    @Column(name = "summary_date", nullable = false)
    private LocalDate summaryDate;

    @Column(name = "total_invoices", nullable = false)
    private int totalInvoices;

    @Column(name = "gross_sales", nullable = false, precision = 12, scale = 2)
    private BigDecimal grossSales = BigDecimal.ZERO;

    @Column(name = "total_discounts", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalDiscounts = BigDecimal.ZERO;

    @Column(name = "total_tax", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalTax = BigDecimal.ZERO;

    @Column(name = "net_sales", nullable = false, precision = 12, scale = 2)
    private BigDecimal netSales = BigDecimal.ZERO;

    @Column(name = "cash_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal cashTotal = BigDecimal.ZERO;

    @Column(name = "upi_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal upiTotal = BigDecimal.ZERO;

    @Column(name = "card_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal cardTotal = BigDecimal.ZERO;

    @Column(name = "other_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal otherTotal = BigDecimal.ZERO;

    @Column(name = "products_sold", nullable = false)
    private int productsSold;

    @Column(name = "total_refunds", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalRefunds = BigDecimal.ZERO;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getStoreId() { return storeId; }
    public void setStoreId(UUID storeId) { this.storeId = storeId; }
    public LocalDate getSummaryDate() { return summaryDate; }
    public void setSummaryDate(LocalDate summaryDate) { this.summaryDate = summaryDate; }
    public int getTotalInvoices() { return totalInvoices; }
    public void setTotalInvoices(int totalInvoices) { this.totalInvoices = totalInvoices; }
    public BigDecimal getGrossSales() { return grossSales; }
    public void setGrossSales(BigDecimal grossSales) { this.grossSales = grossSales; }
    public BigDecimal getTotalDiscounts() { return totalDiscounts; }
    public void setTotalDiscounts(BigDecimal totalDiscounts) { this.totalDiscounts = totalDiscounts; }
    public BigDecimal getTotalTax() { return totalTax; }
    public void setTotalTax(BigDecimal totalTax) { this.totalTax = totalTax; }
    public BigDecimal getNetSales() { return netSales; }
    public void setNetSales(BigDecimal netSales) { this.netSales = netSales; }
    public BigDecimal getCashTotal() { return cashTotal; }
    public void setCashTotal(BigDecimal cashTotal) { this.cashTotal = cashTotal; }
    public BigDecimal getUpiTotal() { return upiTotal; }
    public void setUpiTotal(BigDecimal upiTotal) { this.upiTotal = upiTotal; }
    public BigDecimal getCardTotal() { return cardTotal; }
    public void setCardTotal(BigDecimal cardTotal) { this.cardTotal = cardTotal; }
    public BigDecimal getOtherTotal() { return otherTotal; }
    public void setOtherTotal(BigDecimal otherTotal) { this.otherTotal = otherTotal; }
    public int getProductsSold() { return productsSold; }
    public void setProductsSold(int productsSold) { this.productsSold = productsSold; }
    public BigDecimal getTotalRefunds() { return totalRefunds; }
    public void setTotalRefunds(BigDecimal totalRefunds) { this.totalRefunds = totalRefunds; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
