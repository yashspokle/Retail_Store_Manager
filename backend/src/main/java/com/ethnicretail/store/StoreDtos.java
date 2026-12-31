package com.ethnicretail.store;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public final class StoreDtos {

    private StoreDtos() {}

    public record StoreSettingsDto(
            UUID storeId,
            String shopName,
            String tagline,
            String address,
            String phone,
            String email,
            boolean gstEnabled,
            String gstin,
            String stateCode,
            StoreSettings.PricingMode defaultPricingMode,
            boolean allowAnonymousBilling,
            boolean creditPaymentEnabled,
            String invoicePrefix,
            String returnPolicy,
            String termsAndConditions,
            String receiptFooterMessage,
            OffsetDateTime updatedAt
    ) {
        public static StoreSettingsDto from(StoreSettings s) {
            return new StoreSettingsDto(
                    s.getStoreId(),
                    s.getShopName(),
                    s.getTagline(),
                    s.getAddress(),
                    s.getPhone(),
                    s.getEmail(),
                    s.isGstEnabled(),
                    s.getGstin(),
                    s.getStateCode(),
                    s.getDefaultPricingMode(),
                    s.isAllowAnonymousBilling(),
                    s.isCreditPaymentEnabled(),
                    s.getInvoicePrefix(),
                    s.getReturnPolicy(),
                    s.getTermsAndConditions(),
                    s.getReceiptFooterMessage(),
                    s.getUpdatedAt()
            );
        }
    }

    public record UpdateStoreSettingsRequest(
            @NotBlank @Size(max = 200) String shopName,
            @Size(max = 255) String tagline,
            String address,
            @Size(max = 30) String phone,
            @Size(max = 150) String email,
            boolean gstEnabled,
            @Size(max = 20) String gstin,
            @Size(max = 10) String stateCode,
            @NotNull StoreSettings.PricingMode defaultPricingMode,
            boolean allowAnonymousBilling,
            boolean creditPaymentEnabled,
            @NotBlank @Size(max = 20) String invoicePrefix,
            String returnPolicy,
            String termsAndConditions,
            String receiptFooterMessage
    ) {}

    public record TaxConfigurationDto(
            UUID id,
            String name,
            String hsnCode,
            BigDecimal gstRate,
            boolean taxExempt,
            LocalDate effectiveFrom,
            boolean active
    ) {
        public static TaxConfigurationDto from(TaxConfiguration t) {
            return new TaxConfigurationDto(
                    t.getId(),
                    t.getName(),
                    t.getHsnCode(),
                    t.getGstRate(),
                    t.isTaxExempt(),
                    t.getEffectiveFrom(),
                    t.isActive()
            );
        }
    }

    public record TaxConfigurationRequest(
            @NotBlank @Size(max = 100) String name,
            @Size(max = 20) String hsnCode,
            @NotNull @DecimalMin("0.00") @DecimalMax("28.00") BigDecimal gstRate,
            boolean taxExempt,
            @NotNull LocalDate effectiveFrom,
            boolean active
    ) {}
}
