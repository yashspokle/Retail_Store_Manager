package com.ethnicretail.billing;

import com.ethnicretail.payment.Payment.PaymentMethod;
import com.ethnicretail.payment.Payment.PaymentStatus;
import com.ethnicretail.store.StoreSettings;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class BillingDtos {

    private BillingDtos() {}

    public record SaleItemRequest(
            UUID variantId,
            @Min(1) int quantity,
            @DecimalMin("0.00") BigDecimal itemDiscountAmount,
            String barcodeScanned,
            String manualItemName,
            @DecimalMin("0.01") BigDecimal customUnitPrice,
            @DecimalMin("0.00") @DecimalMax("28.00") BigDecimal manualGstRate,
            String manualHsnCode
    ) {
        public SaleItemRequest(UUID variantId, int quantity, BigDecimal itemDiscountAmount, String barcodeScanned) {
            this(variantId, quantity, itemDiscountAmount, barcodeScanned, null, null, null, null);
        }
    }

    public record PaymentInput(
            @NotNull PaymentMethod paymentMethod,
            @NotNull @DecimalMin("0.01") BigDecimal amount,
            String transactionReference,
            String providerName,
            boolean awaitProviderCallback,
            boolean simulateFailure
    ) {}

    public record CreateSaleRequest(
            String idempotencyKey,
            UUID customerId,
            boolean interState,
            @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal manualDiscountPct,
            String manualDiscountReason,
            String notes,
            @NotEmpty @Valid List<SaleItemRequest> items,
            @NotEmpty @Valid List<PaymentInput> payments
    ) {}

    public record CancelSaleRequest(
            @NotBlank String reason
    ) {}

    public record SaleItemDto(
            UUID id,
            UUID variantId,
            String productName,
            String sku,
            String colour,
            String size,
            String hsnCode,
            String barcode,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal gstRate,
            BigDecimal itemDiscountAmount,
            BigDecimal taxableAmount,
            BigDecimal cgstAmount,
            BigDecimal sgstAmount,
            BigDecimal igstAmount,
            BigDecimal totalTaxAmount,
            BigDecimal lineTotal
    ) {
        public static SaleItemDto from(SaleItem item) {
            return new SaleItemDto(
                    item.getId(),
                    item.getVariantId(),
                    item.getProductNameSnapshot(),
                    item.getSkuSnapshot(),
                    item.getColourSnapshot(),
                    item.getSizeSnapshot(),
                    item.getHsnSnapshot(),
                    item.getBarcodeSnapshot(),
                    item.getQuantity(),
                    item.getUnitPriceSnapshot(),
                    item.getGstRateSnapshot(),
                    item.getItemDiscountAmount(),
                    item.getTaxableAmount(),
                    item.getCgstAmount(),
                    item.getSgstAmount(),
                    item.getIgstAmount(),
                    item.getTotalTaxAmount(),
                    item.getLineTotal()
            );
        }
    }

    public record PaymentDto(
            UUID id,
            UUID saleId,
            PaymentMethod paymentMethod,
            BigDecimal amount,
            PaymentStatus status,
            String transactionReference,
            String providerName,
            boolean providerVerified,
            OffsetDateTime paidAt,
            OffsetDateTime createdAt
    ) {
        public static PaymentDto from(com.ethnicretail.payment.Payment p) {
            return new PaymentDto(
                    p.getId(), p.getSaleId(), p.getPaymentMethod(), p.getAmount(),
                    p.getStatus(), p.getTransactionReference(), p.getProviderName(),
                    p.isProviderVerified(), p.getPaidAt(), p.getCreatedAt()
            );
        }
    }

    public record SaleDto(
            UUID id,
            String invoiceNumber,
            String idempotencyKey,
            UUID customerId,
            String customerName,
            String customerMobile,
            UUID cashierId,
            Sale.SaleStatus status,
            StoreSettings.PricingMode pricingMode,
            boolean interState,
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
            UUID invoiceId,
            String notes,
            OffsetDateTime saleDate,
            List<SaleItemDto> items,
            List<PaymentDto> payments
    ) {}
}
