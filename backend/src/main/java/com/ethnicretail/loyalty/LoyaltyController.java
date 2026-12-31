package com.ethnicretail.loyalty;

import com.ethnicretail.common.PageResponse;
import com.ethnicretail.loyalty.LoyaltyDtos.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class LoyaltyController {

    private final LoyaltyService loyaltyService;

    public LoyaltyController(LoyaltyService loyaltyService) {
        this.loyaltyService = loyaltyService;
    }

    @GetMapping("/customers/{id}/discount")
    public CustomerDiscountEligibilityDto getCustomerDiscount(@PathVariable UUID id) {
        return loyaltyService.evaluateCustomerDiscount(id);
    }

    @GetMapping("/loyalty-rules")
    public List<LoyaltyRuleDto> listRules() {
        return loyaltyService.listRules();
    }

    @PostMapping("/loyalty-rules")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('OWNER')")
    public LoyaltyRuleDto createRule(@Valid @RequestBody LoyaltyRuleRequest request) {
        return loyaltyService.createRule(request);
    }

    @PutMapping("/loyalty-rules/{id}")
    @PreAuthorize("hasRole('OWNER')")
    public LoyaltyRuleDto updateRule(@PathVariable UUID id, @Valid @RequestBody LoyaltyRuleRequest request) {
        return loyaltyService.updateRule(id, request);
    }

    @DeleteMapping("/loyalty-rules/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('OWNER')")
    public void deleteRule(@PathVariable UUID id) {
        loyaltyService.deleteRule(id);
    }

    @GetMapping("/discount-history")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
    public PageResponse<DiscountHistoryDto> listDiscountHistory(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size
    ) {
        return loyaltyService.listDiscountHistory(page, size);
    }
}
