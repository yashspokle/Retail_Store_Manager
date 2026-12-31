package com.ethnicretail.barcode;

import com.ethnicretail.audit.AuditService;
import com.ethnicretail.barcode.Barcode.BarcodeType;
import com.ethnicretail.barcode.BarcodeDtos.*;
import com.ethnicretail.common.ApiException;
import com.ethnicretail.inventory.Inventory;
import com.ethnicretail.inventory.InventoryRepository;
import com.ethnicretail.product.Product;
import com.ethnicretail.product.ProductRepository;
import com.ethnicretail.product.ProductVariant;
import com.ethnicretail.product.ProductVariantRepository;
import com.ethnicretail.security.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class BarcodeService {

    private final BarcodeRepository barcodeRepository;
    private final ProductVariantRepository variantRepository;
    private final ProductRepository productRepository;
    private final InventoryRepository inventoryRepository;
    private final AuditService auditService;

    public BarcodeService(BarcodeRepository barcodeRepository,
                          ProductVariantRepository variantRepository,
                          ProductRepository productRepository,
                          InventoryRepository inventoryRepository,
                          AuditService auditService) {
        this.barcodeRepository = barcodeRepository;
        this.variantRepository = variantRepository;
        this.productRepository = productRepository;
        this.inventoryRepository = inventoryRepository;
        this.auditService = auditService;
    }

    /**
     * Indexed barcode lookup for high-speed POS scanning.
     * Preserves leading zeros and detects unknown, ambiguous, and inactive products.
     */
    @Transactional(readOnly = true)
    public BarcodeScanResult scanBarcode(String rawCode) {
        if (rawCode == null || rawCode.trim().isEmpty()) {
            throw ApiException.badRequest("Barcode value cannot be empty.");
        }
        String code = rawCode.trim();
        UUID storeId = SecurityUtils.currentStoreId();

        List<Barcode> matches = barcodeRepository.findAllByStoreIdAndBarcodeValueAndActiveTrue(storeId, code);
        if (matches.isEmpty()) {
            // Check case-insensitive matches for Code 128 scanners with caps lock differences
            List<Barcode> ciMatches = barcodeRepository.findAllByStoreIdAndBarcodeValueIgnoreCaseAndActiveTrue(storeId, code);
            if (ciMatches.size() > 1) {
                throw ApiException.conflict("AMBIGUOUS_BARCODE",
                        "Ambiguous barcode '" + code + "' matches multiple variants.");
            }
            if (ciMatches.isEmpty()) {
                throw new ApiException(org.springframework.http.HttpStatus.NOT_FOUND,
                        "BARCODE_NOT_FOUND", "Unknown barcode: " + code);
            }
            matches = ciMatches;
        }

        if (matches.size() > 1) {
            throw ApiException.conflict("AMBIGUOUS_BARCODE",
                    "Ambiguous barcode '" + code + "' maps to multiple active variants.");
        }

        Barcode barcode = matches.get(0);
        ProductVariant variant = variantRepository.findByIdAndStoreId(barcode.getVariantId(), storeId)
                .orElseThrow(() -> ApiException.notFound("Variant mapped to barcode not found."));
        Product product = productRepository.findByIdAndStoreId(variant.getProductId(), storeId)
                .orElseThrow(() -> ApiException.notFound("Product mapped to barcode not found."));

        if (!product.isActive() || product.getDeletedAt() != null
                || !variant.isActive() || variant.getDeletedAt() != null) {
            throw ApiException.conflict("INACTIVE_PRODUCT",
                    "Product or variant for barcode '" + code + "' is currently inactive.");
        }

        int stock = inventoryRepository.findByStoreIdAndVariantId(storeId, variant.getId())
                .map(Inventory::getQuantityOnHand)
                .orElse(0);

        return new BarcodeScanResult(
                barcode.getId(),
                barcode.getBarcodeValue(),
                barcode.getBarcodeType(),
                product.getId(),
                product.getName(),
                product.getBrand(),
                product.getFabric(),
                product.getHsnCode(),
                variant.getId(),
                variant.getSku(),
                variant.getColour(),
                variant.getSize(),
                variant.getDesignCode(),
                variant.getSellingPrice(),
                variant.getGstRate(),
                variant.isTaxExempt(),
                stock
        );
    }

    @Transactional
    public BarcodeDto createBarcode(CreateBarcodeRequest request) {
        UUID storeId = SecurityUtils.currentStoreId();
        String value = request.barcodeValue().trim();
        validateBarcodeFormat(value, request.barcodeType());

        ProductVariant variant = variantRepository.findByIdAndStoreId(request.variantId(), storeId)
                .orElseThrow(() -> ApiException.notFound("Product variant not found: " + request.variantId()));

        if (barcodeRepository.existsByStoreIdAndBarcodeValue(storeId, value)) {
            throw ApiException.conflict("DUPLICATE_BARCODE",
                    "Barcode '" + value + "' is already assigned in this store.");
        }

        if (request.overrideSellingPrice() != null) {
            var oldPrice = variant.getSellingPrice();
            var newPrice = com.ethnicretail.common.MoneyUtil.scale(request.overrideSellingPrice());
            if (oldPrice.compareTo(newPrice) != 0) {
                variant.setSellingPrice(newPrice);
                variant.setUpdatedAt(OffsetDateTime.now());
                variantRepository.save(variant);
                auditService.log("PRODUCT_PRICE_CHANGED", "PRODUCT_VARIANT", variant.getId().toString(),
                        Map.of("sku", variant.getSku(), "sellingPrice", oldPrice),
                        Map.of("sku", variant.getSku(), "sellingPrice", newPrice, "source", "BARCODE_MAPPING"));
            }
        }

        Barcode barcode = new Barcode();
        barcode.setId(UUID.randomUUID());
        barcode.setStoreId(storeId);
        barcode.setVariantId(variant.getId());
        barcode.setBarcodeValue(value);
        barcode.setBarcodeType(request.barcodeType());
        barcode.setPrimary(request.primary());
        barcode.setActive(true);
        barcode.setCreatedAt(OffsetDateTime.now());

        Barcode saved = barcodeRepository.save(barcode);
        BarcodeDto dto = BarcodeDto.from(saved);
        auditService.log("BARCODE_CREATED", "BARCODE", saved.getId().toString(), null, dto);
        return dto;
    }

    @Transactional
    public void deleteBarcode(UUID id) {
        UUID storeId = SecurityUtils.currentStoreId();
        Barcode barcode = barcodeRepository.findById(id)
                .filter(b -> b.getStoreId().equals(storeId))
                .orElseThrow(() -> ApiException.notFound("Barcode not found"));

        BarcodeDto old = BarcodeDto.from(barcode);
        barcodeRepository.delete(barcode);
        auditService.log("BARCODE_DELETED", "BARCODE", id.toString(), old, null);
    }

    @Transactional(readOnly = true)
    public List<BarcodeDto> listByVariant(UUID variantId) {
        UUID storeId = SecurityUtils.currentStoreId();
        return barcodeRepository.findByStoreIdAndVariantIdAndActiveTrueOrderByPrimaryDescCreatedAtAsc(storeId, variantId)
                .stream()
                .map(BarcodeDto::from)
                .toList();
    }

    private void validateBarcodeFormat(String value, BarcodeType type) {
        switch (type) {
            case EAN_13 -> {
                if (!value.matches("\\d{13}")) {
                    throw ApiException.badRequest("EAN-13 barcode must contain exactly 13 digits (leading zeros allowed).");
                }
            }
            case EAN_8 -> {
                if (!value.matches("\\d{8}")) {
                    throw ApiException.badRequest("EAN-8 barcode must contain exactly 8 digits.");
                }
            }
            case UPC_A -> {
                if (!value.matches("\\d{12}")) {
                    throw ApiException.badRequest("UPC-A barcode must contain exactly 12 digits.");
                }
            }
            case CODE_128 -> {
                if (!value.matches("[\\x20-\\x7E]{1,64}")) {
                    throw ApiException.badRequest("Code 128 barcode must be 1 to 64 printable ASCII characters.");
                }
            }
        }
    }
}
