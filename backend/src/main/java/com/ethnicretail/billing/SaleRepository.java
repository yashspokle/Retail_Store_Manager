package com.ethnicretail.billing;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SaleRepository extends JpaRepository<Sale, UUID> {

    Optional<Sale> findByIdAndStoreId(UUID id, UUID storeId);

    Optional<Sale> findByStoreIdAndIdempotencyKey(UUID storeId, String idempotencyKey);

    Optional<Sale> findByStoreIdAndInvoiceNumberIgnoreCase(UUID storeId, String invoiceNumber);

    List<Sale> findByStoreIdAndCustomerIdOrderBySaleDateDesc(UUID storeId, UUID customerId);

    @Query("""
            SELECT s FROM Sale s
            WHERE s.storeId = :storeId
              AND (:status IS NULL OR s.status = :status)
              AND (:from IS NULL OR s.saleDate >= :from)
              AND (:to IS NULL OR s.saleDate <= :to)
              AND (:search IS NULL OR LOWER(s.invoiceNumber) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY s.saleDate DESC
            """)
    Page<Sale> searchSales(
            @Param("storeId") UUID storeId,
            @Param("status") Sale.SaleStatus status,
            @Param("from") OffsetDateTime from,
            @Param("to") OffsetDateTime to,
            @Param("search") String search,
            Pageable pageable
    );
}
