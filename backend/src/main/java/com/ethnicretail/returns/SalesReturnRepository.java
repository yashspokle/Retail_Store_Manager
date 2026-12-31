package com.ethnicretail.returns;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SalesReturnRepository extends JpaRepository<SalesReturn, UUID> {
    Optional<SalesReturn> findByIdAndStoreId(UUID id, UUID storeId);
    Page<SalesReturn> findByStoreIdOrderByCreatedAtDesc(UUID storeId, Pageable pageable);
    List<SalesReturn> findByOriginalSaleId(UUID originalSaleId);
}
