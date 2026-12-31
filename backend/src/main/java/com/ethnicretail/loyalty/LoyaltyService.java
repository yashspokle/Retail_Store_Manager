package com.ethnicretail.loyalty;

import com.ethnicretail.audit.AuditService;
import com.ethnicretail.common.ApiException;
import com.ethnicretail.common.MoneyUtil;
import com.ethnicretail.common.PageResponse;
import com.ethnicretail.customer.Customer;
import com.ethnicretail.customer.CustomerLoyalty;
import com.ethnicretail.customer.CustomerLoyaltyRepository;
import com.ethnicretail.customer.CustomerRepository;
import com.ethnicretail.loyalty.LoyaltyDtos.*;
import com.ethnicretail.security.SecurityUtils;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class LoyaltyService {

    private final LoyaltyRuleRepository ruleRepository;
    private final DiscountHistoryRepository discountHistoryRepository;
    private final CustomerRepository customerRepository;
    private final CustomerLoyaltyRepository customerLoyaltyRepository;
    private final AuditService auditService;

    public LoyaltyService(LoyaltyRuleRepository ruleRepository,
                          DiscountHistoryRepository discountHistoryRepository,
                          CustomerRepository customerRepository,
                          CustomerLoyaltyRepository customerLoyaltyRepository,
                          AuditService auditService) {
        this.ruleRepository = ruleRepository;
        this.discountHistoryRepository = discountHistoryRepository;
        this.customerRepository = customerRepository;
        this.customerLoyaltyRepository = customerLoyaltyRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<LoyaltyRuleDto> listRules() {
        return ruleRepository.findByStoreIdOrderByMinCompletedVisitsAscPriorityDesc(SecurityUtils.currentStoreId())
                .stream()
                .map(LoyaltyRuleDto::from)
                .toList();
    }

    @Transactional
    public LoyaltyRuleDto createRule(LoyaltyRuleRequest request) {
        validateRange(request);
        UUID storeId = SecurityUtils.currentStoreId();
        OffsetDateTime now = OffsetDateTime.now();

        LoyaltyRule rule = new LoyaltyRule();
        rule.setId(UUID.randomUUID());
        rule.setStoreId(storeId);
        rule.setName(request.name().trim());
        rule.setMinCompletedVisits(request.minCompletedVisits());
        rule.setMaxCompletedVisits(request.maxCompletedVisits());
        rule.setDiscountPercentage(MoneyUtil.scale(request.discountPercentage()));
        rule.setActive(request.active());
        rule.setValidFrom(request.validFrom());
        rule.setValidUntil(request.validUntil());
        rule.setPriority(request.priority());
        rule.setCreatedBy(SecurityUtils.currentUserId());
        rule.setCreatedAt(now);
        rule.setUpdatedAt(now);

        LoyaltyRule saved = ruleRepository.save(rule);
        LoyaltyRuleDto dto = LoyaltyRuleDto.from(saved);
        auditService.log("LOYALTY_RULE_CREATED", "LOYALTY_RULE", saved.getId().toString(), null, dto);
        return dto;
    }

    @Transactional
    public LoyaltyRuleDto updateRule(UUID id, LoyaltyRuleRequest request) {
        validateRange(request);
        UUID storeId = SecurityUtils.currentStoreId();
        LoyaltyRule rule = ruleRepository.findById(id)
                .filter(r -> r.getStoreId().equals(storeId))
                .orElseThrow(() -> ApiException.notFound("Loyalty rule not found"));

        LoyaltyRuleDto oldDto = LoyaltyRuleDto.from(rule);
        rule.setName(request.name().trim());
        rule.setMinCompletedVisits(request.minCompletedVisits());
        rule.setMaxCompletedVisits(request.maxCompletedVisits());
        rule.setDiscountPercentage(MoneyUtil.scale(request.discountPercentage()));
        rule.setActive(request.active());
        rule.setValidFrom(request.validFrom());
        rule.setValidUntil(request.validUntil());
        rule.setPriority(request.priority());
        rule.setUpdatedAt(OffsetDateTime.now());

        LoyaltyRule saved = ruleRepository.save(rule);
        LoyaltyRuleDto newDto = LoyaltyRuleDto.from(saved);
        auditService.log("LOYALTY_RULE_UPDATED", "LOYALTY_RULE", saved.getId().toString(), oldDto, newDto);
        return newDto;
    }

    @Transactional
    public void deleteRule(UUID id) {
        UUID storeId = SecurityUtils.currentStoreId();
        LoyaltyRule rule = ruleRepository.findById(id)
                .filter(r -> r.getStoreId().equals(storeId))
                .orElseThrow(() -> ApiException.notFound("Loyalty rule not found"));
        LoyaltyRuleDto oldDto = LoyaltyRuleDto.from(rule);
        ruleRepository.delete(rule);
        auditService.log("LOYALTY_RULE_DELETED", "LOYALTY_RULE", id.toString(), oldDto, null);
    }

    @Transactional(readOnly = true)
    public CustomerDiscountEligibilityDto evaluateCustomerDiscount(UUID customerId) {
        UUID storeId = SecurityUtils.currentStoreId();
        return evaluateCustomerDiscount(storeId, customerId);
    }

    @Transactional(readOnly = true)
    public CustomerDiscountEligibilityDto evaluateCustomerDiscount(UUID storeId, UUID customerId) {
        Customer customer = customerRepository.findByIdAndStoreId(customerId, storeId)
                .orElseThrow(() -> ApiException.notFound("Customer not found"));
        int completedVisits = customerLoyaltyRepository.findByCustomerId(customerId)
                .map(CustomerLoyalty::getCompletedVisits)
                .orElse(0);

        OffsetDateTime now = OffsetDateTime.now();
        List<LoyaltyRule> activeRules = ruleRepository.findByStoreIdAndActiveTrueOrderByPriorityDescDiscountPercentageDesc(storeId);

        LoyaltyRule matched = activeRules.stream()
                .filter(r -> r.getMinCompletedVisits() <= completedVisits)
                .filter(r -> r.getMaxCompletedVisits() == null || completedVisits <= r.getMaxCompletedVisits())
                .filter(r -> r.getValidFrom() == null || !now.isBefore(r.getValidFrom()))
                .filter(r -> r.getValidUntil() == null || !now.isAfter(r.getValidUntil()))
                .findFirst()
                .orElse(null);

        return new CustomerDiscountEligibilityDto(
                customer.getId(),
                customer.getName(),
                completedVisits,
                matched != null ? matched.getId() : null,
                matched != null ? matched.getName() : null,
                matched != null ? matched.getDiscountPercentage() : MoneyUtil.ZERO
        );
    }

    @Transactional
    public void recordDiscountHistory(UUID storeId, UUID saleId, UUID customerId, UUID ruleId,
                                      BigDecimal originalPct, BigDecimal finalPct, BigDecimal discountAmount,
                                      boolean manualOverride, String overrideReason, UUID employeeId) {
        DiscountHistory dh = new DiscountHistory();
        dh.setId(UUID.randomUUID());
        dh.setStoreId(storeId);
        dh.setSaleId(saleId);
        dh.setCustomerId(customerId);
        dh.setLoyaltyRuleId(ruleId);
        dh.setOriginalDiscountPct(MoneyUtil.scale(originalPct));
        dh.setFinalDiscountPct(MoneyUtil.scale(finalPct));
        dh.setDiscountAmount(MoneyUtil.scale(discountAmount));
        dh.setManualOverride(manualOverride);
        dh.setOverrideReason(overrideReason);
        dh.setEmployeeId(employeeId);
        dh.setCreatedAt(OffsetDateTime.now());
        discountHistoryRepository.save(dh);
    }

    @Transactional(readOnly = true)
    public PageResponse<DiscountHistoryDto> listDiscountHistory(int page, int size) {
        UUID storeId = SecurityUtils.currentStoreId();
        var result = discountHistoryRepository.findByStoreIdOrderByCreatedAtDesc(storeId, PageRequest.of(page, Math.min(size, 100)))
                .map(DiscountHistoryDto::from);
        return PageResponse.from(result);
    }

    private void validateRange(LoyaltyRuleRequest request) {
        if (request.maxCompletedVisits() != null && request.maxCompletedVisits() < request.minCompletedVisits()) {
            throw ApiException.badRequest("maxCompletedVisits cannot be less than minCompletedVisits.");
        }
        if (request.validFrom() != null && request.validUntil() != null
                && request.validUntil().isBefore(request.validFrom())) {
            throw ApiException.badRequest("validUntil cannot be before validFrom.");
        }
    }
}
