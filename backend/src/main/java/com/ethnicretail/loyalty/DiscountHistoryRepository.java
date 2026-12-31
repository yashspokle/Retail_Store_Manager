package com.ethnicretail.loyalty;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface DiscountHistoryRepository extends JpaRepository<DiscountHistory, UUID> {
    Page<DiscountHistory> findByStoreIdOrderByCreatedAtDesc(UUID storeId, Pageable pageable);
}
