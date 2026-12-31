package com.ethnicretail.customer;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CustomerServiceTicketRepository extends JpaRepository<CustomerServiceTicket, UUID> {
    List<CustomerServiceTicket> findByStoreIdAndCustomerIdOrderByCreatedAtDesc(UUID storeId, UUID customerId);
}
