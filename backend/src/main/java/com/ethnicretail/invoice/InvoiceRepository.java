package com.ethnicretail.invoice;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface InvoiceRepository extends JpaRepository<Invoice, UUID> {
    Optional<Invoice> findByIdAndStoreId(UUID id, UUID storeId);
    Optional<Invoice> findBySaleIdAndStoreId(UUID saleId, UUID storeId);
    Optional<Invoice> findByStoreIdAndInvoiceNumberIgnoreCase(UUID storeId, String invoiceNumber);
}
