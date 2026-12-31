package com.ethnicretail.returns;

import com.ethnicretail.payment.Payment.PaymentMethod;
import com.ethnicretail.returns.SalesReturn.RefundStatus;
import com.ethnicretail.returns.SalesReturnItem.StockCondition;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class ReturnDtos {

    private ReturnDtos() {}

    public record ReturnItemRequest(
            @NotNull UUID saleItemId,
            @Min(1) int quantity,
            @NotNull StockCondition stockCondition,
            boolean inspected,
            String notes
    ) {}

    public record CreateReturnRequest(
            @NotNull UUID originalSaleId,
            @NotNull PaymentMethod refundMethod,
            @NotBlank String reason,
            @NotEmpty @Valid List<ReturnItemRequest> items
    ) {}

    public record ReturnItemDto(
            UUID id,
            UUID saleItemId,
            UUID variantId,
            String productName,
            String sku,
            int quantity,
            BigDecimal unitRefundAmount,
            BigDecimal totalRefundAmount,
            StockCondition stockCondition,
            boolean inspected,
            String notes
    ) {}

    public record SalesReturnDto(
            UUID id,
            UUID originalSaleId,
            String originalInvoiceNumber,
            String returnNumber,
            UUID customerId,
            UUID processedBy,
            BigDecimal totalRefundAmount,
            PaymentMethod refundMethod,
            RefundStatus refundStatus,
            String reason,
            OffsetDateTime createdAt,
            List<ReturnItemDto> items
    ) {}
}
