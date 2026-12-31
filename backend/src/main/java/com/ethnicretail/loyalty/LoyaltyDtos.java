package com.ethnicretail.loyalty;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public final class LoyaltyDtos {

    private LoyaltyDtos() {}

    public record LoyaltyRuleDto(
            UUID id,
            String name,
            int minCompletedVisits,
            Integer maxCompletedVisits,
            BigDecimal discountPercentage,
            boolean active,
            OffsetDateTime validFrom,
            OffsetDateTime validUntil,
            int priority
    ) {
        public static LoyaltyRuleDto from(LoyaltyRule r) {
            return new LoyaltyRuleDto(
                    r.getId(),
                    r.getName(),
                    r.getMinCompletedVisits(),
                    r.getMaxCompletedVisits(),
                    r.getDiscountPercentage(),
                    r.isActive(),
                    r.getValidFrom(),
                    r.getValidUntil(),
                    r.getPriority()
            );
        }
    }

    public record LoyaltyRuleRequest(
            @NotBlank @Size(max = 120) String name,
            @Min(0) int minCompletedVisits,
            @Min(0) Integer maxCompletedVisits,
            @NotNull @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal discountPercentage,
            boolean active,
            OffsetDateTime validFrom,
            OffsetDateTime validUntil,
            int priority
    ) {}

    public record CustomerDiscountEligibilityDto(
            UUID customerId,
            String customerName,
            int completedVisits,
            UUID matchedRuleId,
            String matchedRuleName,
            BigDecimal eligibleDiscountPct
    ) {}

    public record DiscountHistoryDto(
            UUID id,
            UUID saleId,
            UUID customerId,
            UUID loyaltyRuleId,
            BigDecimal originalDiscountPct,
            BigDecimal finalDiscountPct,
            BigDecimal discountAmount,
            boolean manualOverride,
            String overrideReason,
            UUID employeeId,
            OffsetDateTime createdAt
    ) {
        public static DiscountHistoryDto from(DiscountHistory d) {
            return new DiscountHistoryDto(
                    d.getId(), d.getSaleId(), d.getCustomerId(), d.getLoyaltyRuleId(),
                    d.getOriginalDiscountPct(), d.getFinalDiscountPct(), d.getDiscountAmount(),
                    d.isManualOverride(), d.getOverrideReason(), d.getEmployeeId(), d.getCreatedAt()
            );
        }
    }
}
