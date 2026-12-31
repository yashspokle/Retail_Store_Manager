package com.ethnicretail.billing;

import com.ethnicretail.billing.BillingDtos.*;
import com.ethnicretail.billing.Sale.SaleStatus;
import com.ethnicretail.common.PageResponse;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class BillingController {

    private final BillingService billingService;

    public BillingController(BillingService billingService) {
        this.billingService = billingService;
    }

    @PostMapping("/sales")
    @ResponseStatus(HttpStatus.CREATED)
    public SaleDto createSale(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreateSaleRequest request
    ) {
        return billingService.createSale(request, idempotencyKey);
    }

    @GetMapping("/sales")
    public PageResponse<SaleDto> listSales(
            @RequestParam(required = false) SaleStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime to,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return billingService.listSales(status, from, to, search, page, size);
    }

    @GetMapping("/sales/{id}")
    public SaleDto getSale(@PathVariable UUID id) {
        return billingService.getSale(id);
    }

    @GetMapping("/sales/by-invoice/{invoiceNumber}")
    public SaleDto getByInvoiceNumber(@PathVariable String invoiceNumber) {
        return billingService.getByInvoiceNumber(invoiceNumber);
    }

    @PostMapping("/sales/{id}/cancel")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
    public SaleDto cancelSale(@PathVariable UUID id, @Valid @RequestBody CancelSaleRequest request) {
        return billingService.cancelSale(id, request);
    }

    @GetMapping("/customers/{id}/history")
    public List<SaleDto> customerPurchaseHistory(@PathVariable UUID id) {
        return billingService.getCustomerPurchaseHistory(id);
    }
}
