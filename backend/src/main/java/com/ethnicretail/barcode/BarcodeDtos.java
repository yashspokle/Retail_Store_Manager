package com.ethnicretail.barcode;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public final class BarcodeDtos {

    private BarcodeDtos() {}

    public record BarcodeDto(
            UUID id,
            UUID variantId,
            String barcodeValue,
            Barcode.BarcodeType barcodeType,
            boolean primary,
            boolean active,
            OffsetDateTime createdAt
    ) {
        public static BarcodeDto from(Barcode b) {
            return new BarcodeDto(b.getId(), b.getVariantId(), b.getBarcodeValue(),
                    b.getBarcodeType(), b.isPrimary(), b.isActive(), b.getCreatedAt());
        }
    }

    public record CreateBarcodeRequest(
            @NotNull UUID variantId,
            @NotBlank @Size(max = 64) String barcodeValue,
            @NotNull Barcode.BarcodeType barcodeType,
            boolean primary,
            @DecimalMin("0.01") BigDecimal overrideSellingPrice
    ) {
        public CreateBarcodeRequest(UUID variantId, String barcodeValue, Barcode.BarcodeType barcodeType, boolean primary) {
            this(variantId, barcodeValue, barcodeType, primary, null);
        }
    }

    public record BarcodeScanResult(
            UUID barcodeId,
            String barcodeValue,
            Barcode.BarcodeType barcodeType,
            UUID productId,
            String productName,
            String brand,
            String fabric,
            String hsnCode,
            UUID variantId,
            String sku,
            String colour,
            String size,
            String designCode,
            BigDecimal sellingPrice,
            BigDecimal gstRate,
            boolean taxExempt,
            int quantityOnHand
    ) {}
}
