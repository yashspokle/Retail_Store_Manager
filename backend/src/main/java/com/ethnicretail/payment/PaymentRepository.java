package com.ethnicretail.payment;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {
    List<Payment> findBySaleIdOrderByCreatedAtAsc(UUID saleId);
    List<Payment> findBySaleIdIn(List<UUID> saleIds);
    Optional<Payment> findByStoreIdAndTransactionReference(UUID storeId, String transactionReference);
}
