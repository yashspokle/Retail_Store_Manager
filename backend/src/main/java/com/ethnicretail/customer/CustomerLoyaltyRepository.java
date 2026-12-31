package com.ethnicretail.customer;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CustomerLoyaltyRepository extends JpaRepository<CustomerLoyalty, UUID> {
    Optional<CustomerLoyalty> findByCustomerId(UUID customerId);
    List<CustomerLoyalty> findByCustomerIdIn(List<UUID> customerIds);
}
