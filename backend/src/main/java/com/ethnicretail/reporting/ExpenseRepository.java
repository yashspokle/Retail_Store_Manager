package com.ethnicretail.reporting;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface ExpenseRepository extends JpaRepository<Expense, UUID> {
    List<Expense> findByStoreIdAndExpenseDateBetweenOrderByExpenseDateDesc(UUID storeId, LocalDate from, LocalDate to);
}
