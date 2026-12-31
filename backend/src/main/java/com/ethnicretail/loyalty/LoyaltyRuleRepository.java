package com.ethnicretail.loyalty;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface LoyaltyRuleRepository extends JpaRepository<LoyaltyRule, UUID> {
    List<LoyaltyRule> findByStoreIdOrderByMinCompletedVisitsAscPriorityDesc(UUID storeId);
    List<LoyaltyRule> findByStoreIdAndActiveTrueOrderByPriorityDescDiscountPercentageDesc(UUID storeId);
}
