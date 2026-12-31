package com.ethnicretail.barcode;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BarcodeRepository extends JpaRepository<Barcode, UUID> {
    List<Barcode> findAllByStoreIdAndBarcodeValueAndActiveTrue(UUID storeId, String barcodeValue);
    List<Barcode> findAllByStoreIdAndBarcodeValueIgnoreCaseAndActiveTrue(UUID storeId, String barcodeValue);
    Optional<Barcode> findByStoreIdAndBarcodeValue(UUID storeId, String barcodeValue);
    boolean existsByStoreIdAndBarcodeValue(UUID storeId, String barcodeValue);
    List<Barcode> findByStoreIdAndVariantIdAndActiveTrueOrderByPrimaryDescCreatedAtAsc(UUID storeId, UUID variantId);
    List<Barcode> findByVariantIdInAndActiveTrue(List<UUID> variantIds);
}
