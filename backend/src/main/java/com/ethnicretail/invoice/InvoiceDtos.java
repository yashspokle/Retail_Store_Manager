package com.ethnicretail.invoice;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class InvoiceDtos {

    private InvoiceDtos() {}

    public enum InvoiceFormat {
        A4,
        THERMAL_80MM
    }

    public record InvoiceSnapshotItem(
            String productName,
            String sku,
            String colour,
            String size,
            String hsnCode,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal itemDiscount,
            BigDecimal gstRate,
            BigDecimal taxableAmount,
            BigDecimal cgstAmount,
            BigDecimal sgstAmount,
            BigDecimal igstAmount,
            BigDecimal totalTaxAmount,
            BigDecimal lineTotal
    ) {}

    public record InvoiceSnapshotPayment(
            String method,
            BigDecimal amount,
            String status,
            String reference
    ) {}

    public record InvoiceSnapshot(
            String invoiceNumber,
            OffsetDateTime issuedAt,
            String shopName,
            String tagline,
            String shopAddress,
            String shopPhone,
            String shopEmail,
            boolean gstEnabled,
            String gstin,
            String pricingMode,
            boolean interState,
            String cashierName,
            String customerName,
            String customerMobile,
            String customerAddress,
            List<InvoiceSnapshotItem> items,
            BigDecimal grossAmount,
            BigDecimal itemDiscountAmount,
            BigDecimal loyaltyDiscountPct,
            BigDecimal loyaltyDiscountAmount,
            BigDecimal manualDiscountPct,
            BigDecimal manualDiscountAmount,
            BigDecimal totalDiscountAmount,
            BigDecimal taxableAmount,
            BigDecimal cgstAmount,
            BigDecimal sgstAmount,
            BigDecimal igstAmount,
            BigDecimal totalTaxAmount,
            BigDecimal netPayableAmount,
            BigDecimal paidAmount,
            String amountInWords,
            List<InvoiceSnapshotPayment> payments,
            String returnPolicy,
            String termsAndConditions,
            String receiptFooterMessage
    ) {}

    public record InvoiceDto(
            UUID id,
            UUID saleId,
            String invoiceNumber,
            int reprintCount,
            OffsetDateTime issuedAt,
            InvoiceSnapshot snapshot
    ) {}
}
