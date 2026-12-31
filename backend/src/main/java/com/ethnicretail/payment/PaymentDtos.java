package com.ethnicretail.payment;

import com.ethnicretail.payment.Payment.PaymentMethod;
import com.ethnicretail.payment.Payment.PaymentStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

public final class PaymentDtos {

    private PaymentDtos() {}

    public record AddPaymentRequest(
            @NotNull PaymentMethod paymentMethod,
            @NotNull @DecimalMin("0.01") BigDecimal amount,
            String transactionReference,
            String providerName
    ) {}

    public record UpiCallbackRequest(
            @NotNull UUID paymentId,
            @NotBlank String transactionReference,
            @NotNull PaymentStatus status,
            @NotNull BigDecimal amount,
            String providerName
    ) {}
}
