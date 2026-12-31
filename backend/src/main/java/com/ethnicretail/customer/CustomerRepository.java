package com.ethnicretail.customer;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface CustomerRepository extends JpaRepository<Customer, UUID> {

    Optional<Customer> findByIdAndStoreId(UUID id, UUID storeId);

    Optional<Customer> findByStoreIdAndMobileNumber(UUID storeId, String mobileNumber);

    boolean existsByStoreIdAndMobileNumber(UUID storeId, String mobileNumber);

    @Query("""
            SELECT c FROM Customer c
            WHERE c.storeId = :storeId
              AND (:search IS NULL OR c.mobileNumber LIKE CONCAT('%', :search, '%')
                   OR LOWER(c.name) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY c.updatedAt DESC
            """)
    Page<Customer> searchCustomers(@Param("storeId") UUID storeId,
                                   @Param("search") String search,
                                   Pageable pageable);
}
