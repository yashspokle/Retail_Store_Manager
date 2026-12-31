package com.ethnicretail.inventory;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface StockBatchRepository extends JpaRepository<StockBatch, UUID> {
    List<StockBatch> findByStoreIdAndVariantIdOrderByReceivedAtDesc(UUID storeId, UUID variantId);
}
