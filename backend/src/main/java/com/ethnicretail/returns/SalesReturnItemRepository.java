package com.ethnicretail.returns;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface SalesReturnItemRepository extends JpaRepository<SalesReturnItem, UUID> {
    List<SalesReturnItem> findByReturnId(UUID returnId);

    @Query("SELECT COALESCE(SUM(ri.quantity), 0) FROM SalesReturnItem ri WHERE ri.saleItemId = :saleItemId")
    int sumReturnedQuantityForSaleItem(@Param("saleItemId") UUID saleItemId);
}
