package com.ethnicretail.product;

import com.ethnicretail.barcode.Barcode;
import com.ethnicretail.barcode.BarcodeDtos.BarcodeDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class ProductDtos {

    private ProductDtos() {}

    public record CategoryDto(
            UUID id,
            String name,
            String description,
            int displayOrder,
            boolean active
    ) {
        public static CategoryDto from(Category c) {
            return new CategoryDto(c.getId(), c.getName(), c.getDescription(), c.getDisplayOrder(), c.isActive());
        }
    }

    public record CategoryRequest(
            @NotBlank @Size(max = 120) String name,
            String description,
            int displayOrder,
            boolean active
    ) {}

    public record VariantDto(
            UUID id,
            UUID productId,
            String sku,
            String colour,
            String size,
            String designCode,
            BigDecimal purchasePrice,
            BigDecimal sellingPrice,
            BigDecimal gstRate,
            boolean taxExempt,
            boolean active,
            int quantityOnHand,
            int lowStockThreshold,
            List<BarcodeDto> barcodes
    ) {}

    public record CreateVariantRequest(
            @NotBlank @Size(max = 100) String sku,
            @Size(max = 80) String colour,
            @Size(max = 50) String size,
            @Size(max = 80) String designCode,
            @NotNull @DecimalMin("0.00") BigDecimal purchasePrice,
            @NotNull @DecimalMin("0.01") BigDecimal sellingPrice,
            @NotNull @DecimalMin("0.00") @DecimalMax("28.00") BigDecimal gstRate,
            boolean taxExempt,
            @Min(0) int initialStock,
            @Min(0) Integer lowStockThreshold,
            @Size(max = 64) String initialBarcode,
            Barcode.BarcodeType initialBarcodeType
    ) {}

    public record UpdateVariantRequest(
            @NotBlank @Size(max = 100) String sku,
            @Size(max = 80) String colour,
            @Size(max = 50) String size,
            @Size(max = 80) String designCode,
            @NotNull @DecimalMin("0.00") BigDecimal purchasePrice,
            @NotNull @DecimalMin("0.01") BigDecimal sellingPrice,
            @NotNull @DecimalMin("0.00") @DecimalMax("28.00") BigDecimal gstRate,
            boolean taxExempt,
            boolean active
    ) {}

    public record ProductDto(
            UUID id,
            UUID categoryId,
            String categoryName,
            String name,
            String brand,
            String description,
            String fabric,
            String hsnCode,
            String imageUrl,
            boolean active,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt,
            List<VariantDto> variants
    ) {}

    public record CreateProductRequest(
            @NotNull UUID categoryId,
            @NotBlank @Size(max = 200) String name,
            @Size(max = 120) String brand,
            String description,
            @Size(max = 120) String fabric,
            @Size(max = 20) String hsnCode,
            @Size(max = 500) String imageUrl,
            boolean active,
            @Valid List<CreateVariantRequest> variants
    ) {}

    public record UpdateProductRequest(
            @NotNull UUID categoryId,
            @NotBlank @Size(max = 200) String name,
            @Size(max = 120) String brand,
            String description,
            @Size(max = 120) String fabric,
            @Size(max = 20) String hsnCode,
            @Size(max = 500) String imageUrl,
            boolean active
    ) {}

    public record PosVariantSearchDto(
            UUID variantId,
            UUID productId,
            String productName,
            String brand,
            String fabric,
            String hsnCode,
            String sku,
            String colour,
            String size,
            String designCode,
            BigDecimal sellingPrice,
            BigDecimal gstRate,
            boolean taxExempt,
            int quantityOnHand,
            String primaryBarcode
    ) {}

    public record StatusToggleRequest(boolean active) {}
}
