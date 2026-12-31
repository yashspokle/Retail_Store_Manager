package com.ethnicretail.billing;

import com.ethnicretail.audit.AuditService;
import com.ethnicretail.billing.BillingDtos.*;
import com.ethnicretail.billing.Sale.SaleStatus;
import com.ethnicretail.common.ApiException;
import com.ethnicretail.common.MoneyUtil;
import com.ethnicretail.common.PageResponse;
import com.ethnicretail.customer.Customer;
import com.ethnicretail.customer.CustomerRepository;
import com.ethnicretail.customer.CustomerService;
import com.ethnicretail.inventory.InventoryMovement.MovementType;
import com.ethnicretail.inventory.InventoryService;
import com.ethnicretail.invoice.Invoice;
import com.ethnicretail.invoice.InvoiceRepository;
import com.ethnicretail.invoice.InvoiceService;
import com.ethnicretail.loyalty.LoyaltyDtos.CustomerDiscountEligibilityDto;
import com.ethnicretail.loyalty.LoyaltyService;
import com.ethnicretail.payment.Payment;
import com.ethnicretail.payment.Payment.PaymentMethod;
import com.ethnicretail.payment.Payment.PaymentStatus;
import com.ethnicretail.payment.PaymentRepository;
import com.ethnicretail.product.Product;
import com.ethnicretail.product.ProductRepository;
import com.ethnicretail.product.ProductVariant;
import com.ethnicretail.product.ProductVariantRepository;
import com.ethnicretail.security.SecurityUtils;
import com.ethnicretail.security.UserRole;
import com.ethnicretail.store.StoreService;
import com.ethnicretail.store.StoreSettings;
import com.ethnicretail.store.StoreSettings.PricingMode;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class BillingService {

    private final SaleRepository saleRepository;
    private final SaleItemRepository saleItemRepository;
    private final PaymentRepository paymentRepository;
    private final InvoiceRepository invoiceRepository;
    private final ProductVariantRepository variantRepository;
    private final ProductRepository productRepository;
    private final CustomerRepository customerRepository;
    private final StoreService storeService;
    private final InventoryService inventoryService;
    private final LoyaltyService loyaltyService;
    private final CustomerService customerService;
    private final InvoiceService invoiceService;
    private final AuditService auditService;

    public BillingService(SaleRepository saleRepository,
                          SaleItemRepository saleItemRepository,
                          PaymentRepository paymentRepository,
                          InvoiceRepository invoiceRepository,
                          ProductVariantRepository variantRepository,
                          ProductRepository productRepository,
                          CustomerRepository customerRepository,
                          StoreService storeService,
                          InventoryService inventoryService,
                          LoyaltyService loyaltyService,
                          CustomerService customerService,
                          InvoiceService invoiceService,
                          AuditService auditService) {
        this.saleRepository = saleRepository;
        this.saleItemRepository = saleItemRepository;
        this.paymentRepository = paymentRepository;
        this.invoiceRepository = invoiceRepository;
        this.variantRepository = variantRepository;
        this.productRepository = productRepository;
        this.customerRepository = customerRepository;
        this.storeService = storeService;
        this.inventoryService = inventoryService;
        this.loyaltyService = loyaltyService;
        this.customerService = customerService;
        this.invoiceService = invoiceService;
        this.auditService = auditService;
    }

    @Transactional
    public SaleDto createSale(CreateSaleRequest request, String headerIdempotencyKey) {
        UUID storeId = SecurityUtils.currentStoreId();
        UUID cashierId = SecurityUtils.currentUserId();
        String idempotencyKey = (headerIdempotencyKey != null && !headerIdempotencyKey.isBlank())
                ? headerIdempotencyKey.trim()
                : (request.idempotencyKey() != null && !request.idempotencyKey().isBlank()
                ? request.idempotencyKey().trim() : null);

        if (idempotencyKey == null) {
            throw ApiException.badRequest("Idempotency key is required to prevent duplicate transactions.");
        }

        // Duplicate request protection
        Optional<Sale> existing = saleRepository.findByStoreIdAndIdempotencyKey(storeId, idempotencyKey);
        if (existing.isPresent()) {
            return buildSaleDto(existing.get());
        }

        StoreSettings settings = storeService.getSettingsEntity(storeId);
        if (!settings.isAllowAnonymousBilling() && request.customerId() == null) {
            throw ApiException.badRequest("Customer selection is required by store policy.");
        }

        Customer customer = null;
        if (request.customerId() != null) {
            customer = customerRepository.findByIdAndStoreId(request.customerId(), storeId)
                    .orElseThrow(() -> ApiException.notFound("Customer not found."));
        }

        // Evaluate loyalty eligibility on backend
        CustomerDiscountEligibilityDto loyaltyEval = customer != null
                ? loyaltyService.evaluateCustomerDiscount(storeId, customer.getId())
                : null;
        BigDecimal eligibleLoyaltyPct = loyaltyEval != null ? loyaltyEval.eligibleDiscountPct() : MoneyUtil.ZERO;

        // Validate manual discount authorization
        boolean isManualOverride = request.manualDiscountPct() != null;
        BigDecimal finalBillDiscountPct;
        BigDecimal loyaltyPctApplied = MoneyUtil.ZERO;
        BigDecimal manualPctApplied = MoneyUtil.ZERO;

        if (isManualOverride) {
            if (!SecurityUtils.hasRole(UserRole.OWNER) && !SecurityUtils.hasRole(UserRole.MANAGER)) {
                throw ApiException.forbidden("Manual discount overrides require MANAGER or OWNER authorization.");
            }
            if (request.manualDiscountReason() == null || request.manualDiscountReason().isBlank()) {
                throw ApiException.badRequest("A reason is required when applying a manual discount override.");
            }
            manualPctApplied = MoneyUtil.scale(request.manualDiscountPct());
            finalBillDiscountPct = manualPctApplied;
        } else {
            loyaltyPctApplied = eligibleLoyaltyPct;
            finalBillDiscountPct = eligibleLoyaltyPct;
        }

        // Resolve variants & prices exclusively on backend
        List<LineCalc> lines = new ArrayList<>();
        BigDecimal grossAmount = MoneyUtil.ZERO;
        BigDecimal totalItemDiscount = MoneyUtil.ZERO;

        for (SaleItemRequest itemReq : request.items()) {
            ProductVariant variant = null;
            Product product = null;
            BigDecimal unitPrice;

            if (itemReq.variantId() != null) {
                variant = variantRepository.findByIdAndStoreId(itemReq.variantId(), storeId)
                        .orElseThrow(() -> ApiException.notFound("Variant not found: " + itemReq.variantId()));
                product = productRepository.findByIdAndStoreId(variant.getProductId(), storeId)
                        .orElseThrow(() -> ApiException.notFound("Product not found"));

                if (!product.isActive() || product.getDeletedAt() != null
                        || !variant.isActive() || variant.getDeletedAt() != null) {
                    throw ApiException.conflict("INACTIVE_PRODUCT",
                            "Product/variant " + variant.getSku() + " is inactive and cannot be billed.");
                }

                BigDecimal catalogPrice = MoneyUtil.scale(variant.getSellingPrice());
                if (itemReq.customUnitPrice() != null
                        && MoneyUtil.scale(itemReq.customUnitPrice()).compareTo(catalogPrice) != 0) {
                    if (!SecurityUtils.hasRole(UserRole.OWNER) && !SecurityUtils.hasRole(UserRole.MANAGER)) {
                        throw ApiException.forbidden("Overriding a barcoded item's price requires MANAGER or OWNER authorization.");
                    }
                    unitPrice = MoneyUtil.scale(itemReq.customUnitPrice());
                } else {
                    unitPrice = catalogPrice;
                }
            } else {
                if (itemReq.manualItemName() == null || itemReq.manualItemName().isBlank()) {
                    throw ApiException.badRequest("manualItemName is required for unbarcoded items.");
                }
                if (itemReq.customUnitPrice() == null || itemReq.customUnitPrice().compareTo(BigDecimal.ZERO) <= 0) {
                    throw ApiException.badRequest("A positive customUnitPrice is required for unbarcoded items.");
                }
                unitPrice = MoneyUtil.scale(itemReq.customUnitPrice());
            }

            BigDecimal lineGross = MoneyUtil.scale(unitPrice.multiply(BigDecimal.valueOf(itemReq.quantity())));
            BigDecimal itemDisc = itemReq.itemDiscountAmount() != null
                    ? MoneyUtil.scale(itemReq.itemDiscountAmount()) : MoneyUtil.ZERO;

            if (itemDisc.compareTo(BigDecimal.ZERO) > 0
                    && !SecurityUtils.hasRole(UserRole.OWNER)
                    && !SecurityUtils.hasRole(UserRole.MANAGER)) {
                throw ApiException.forbidden("Item-level manual discounts require MANAGER or OWNER authorization.");
            }
            if (itemDisc.compareTo(lineGross) > 0) {
                String label = variant != null ? variant.getSku() : itemReq.manualItemName();
                throw ApiException.badRequest("Item discount cannot exceed line amount for " + label);
            }

            BigDecimal afterItemDisc = lineGross.subtract(itemDisc);
            grossAmount = grossAmount.add(lineGross);
            totalItemDiscount = totalItemDiscount.add(itemDisc);
            lines.add(new LineCalc(product, variant, itemReq, unitPrice, lineGross, itemDisc, afterItemDisc));
        }

        // Calculate bill-level discount & tax per line
        BigDecimal totalBillDiscount = MoneyUtil.ZERO;
        BigDecimal totalTaxable = MoneyUtil.ZERO;
        BigDecimal totalCgst = MoneyUtil.ZERO;
        BigDecimal totalSgst = MoneyUtil.ZERO;
        BigDecimal totalIgst = MoneyUtil.ZERO;
        BigDecimal totalTax = MoneyUtil.ZERO;
        BigDecimal netPayable = MoneyUtil.ZERO;

        PricingMode pricingMode = settings.getDefaultPricingMode();
        boolean gstEnabled = settings.isGstEnabled();

        List<SaleItem> saleItems = new ArrayList<>();
        OffsetDateTime now = OffsetDateTime.now();
        UUID saleId = UUID.randomUUID();

        for (LineCalc lc : lines) {
            BigDecimal billDisc = MoneyUtil.pctOf(lc.afterItemDisc, finalBillDiscountPct);
            BigDecimal lineNetAfterDiscount = MoneyUtil.nonNegative(lc.afterItemDisc.subtract(billDisc));
            totalBillDiscount = totalBillDiscount.add(billDisc);

            BigDecimal gstRate;
            if (!gstEnabled) {
                gstRate = MoneyUtil.ZERO;
            } else if (lc.variant != null) {
                gstRate = lc.variant.isTaxExempt() ? MoneyUtil.ZERO : MoneyUtil.scale(lc.variant.getGstRate());
            } else {
                gstRate = lc.itemReq.manualGstRate() != null ? MoneyUtil.scale(lc.itemReq.manualGstRate()) : MoneyUtil.ZERO;
            }

            BigDecimal taxable;
            BigDecimal taxAmt;
            BigDecimal lineTotal;

            if (!gstEnabled || gstRate.compareTo(BigDecimal.ZERO) == 0) {
                taxable = lineNetAfterDiscount;
                taxAmt = MoneyUtil.ZERO;
                lineTotal = lineNetAfterDiscount;
            } else if (pricingMode == PricingMode.INCLUSIVE) {
                BigDecimal divisor = BigDecimal.ONE.add(gstRate.divide(MoneyUtil.HUNDRED, 4, RoundingMode.HALF_UP));
                taxable = lineNetAfterDiscount.divide(divisor, 2, RoundingMode.HALF_UP);
                taxAmt = lineNetAfterDiscount.subtract(taxable);
                lineTotal = lineNetAfterDiscount;
            } else {
                taxable = lineNetAfterDiscount;
                taxAmt = MoneyUtil.pctOf(taxable, gstRate);
                lineTotal = taxable.add(taxAmt);
            }

            BigDecimal cgst = MoneyUtil.ZERO;
            BigDecimal sgst = MoneyUtil.ZERO;
            BigDecimal igst = MoneyUtil.ZERO;
            if (taxAmt.compareTo(BigDecimal.ZERO) > 0) {
                if (request.interState()) {
                    igst = taxAmt;
                } else {
                    cgst = taxAmt.divide(new BigDecimal("2"), 2, RoundingMode.HALF_UP);
                    sgst = taxAmt.subtract(cgst);
                }
            }

            totalTaxable = totalTaxable.add(taxable);
            totalCgst = totalCgst.add(cgst);
            totalSgst = totalSgst.add(sgst);
            totalIgst = totalIgst.add(igst);
            totalTax = totalTax.add(taxAmt);
            netPayable = netPayable.add(lineTotal);

            SaleItem si = new SaleItem();
            si.setId(UUID.randomUUID());
            si.setSaleId(saleId);
            si.setVariantId(lc.variant != null ? lc.variant.getId() : null);
            si.setProductNameSnapshot(lc.product != null ? lc.product.getName() : lc.itemReq.manualItemName().trim());
            si.setSkuSnapshot(lc.variant != null ? lc.variant.getSku() : "MANUAL");
            si.setColourSnapshot(lc.variant != null ? lc.variant.getColour() : null);
            si.setSizeSnapshot(lc.variant != null ? lc.variant.getSize() : null);
            si.setHsnSnapshot(lc.product != null ? lc.product.getHsnCode() : lc.itemReq.manualHsnCode());
            si.setBarcodeSnapshot(lc.itemReq.barcodeScanned());
            si.setQuantity(lc.itemReq.quantity());
            si.setUnitPriceSnapshot(lc.unitPrice);
            si.setGstRateSnapshot(gstRate);
            si.setItemDiscountAmount(lc.itemDisc);
            si.setTaxableAmount(taxable);
            si.setCgstAmount(cgst);
            si.setSgstAmount(sgst);
            si.setIgstAmount(igst);
            si.setTotalTaxAmount(taxAmt);
            si.setLineTotal(lineTotal);
            saleItems.add(si);
        }

        BigDecimal loyaltyDiscountAmount = isManualOverride ? MoneyUtil.ZERO : MoneyUtil.scale(totalBillDiscount);
        BigDecimal manualDiscountAmount = isManualOverride ? MoneyUtil.scale(totalBillDiscount) : MoneyUtil.ZERO;
        BigDecimal totalDiscountAmount = MoneyUtil.scale(totalItemDiscount.add(totalBillDiscount));

        // Validate & process payments
        BigDecimal submittedPaymentSum = BigDecimal.ZERO;
        boolean hasPendingGateway = false;
        List<Payment> payments = new ArrayList<>();

        for (PaymentInput pIn : request.payments()) {
            if (pIn.paymentMethod() == PaymentMethod.CREDIT && !settings.isCreditPaymentEnabled()) {
                throw ApiException.badRequest("CREDIT payment is disabled in store settings.");
            }
            if (pIn.simulateFailure()) {
                throw ApiException.badRequest("Payment failed via " + pIn.paymentMethod() + ". Transaction rolled back.");
            }
            Payment p = new Payment();
            p.setId(UUID.randomUUID());
            p.setStoreId(storeId);
            p.setSaleId(saleId);
            p.setPaymentMethod(pIn.paymentMethod());
            p.setAmount(MoneyUtil.scale(pIn.amount()));
            p.setTransactionReference(pIn.transactionReference());
            p.setProviderName(pIn.providerName());
            p.setCreatedBy(cashierId);
            p.setCreatedAt(now);

            if (pIn.paymentMethod() == PaymentMethod.UPI && pIn.awaitProviderCallback()) {
                p.setStatus(PaymentStatus.PENDING);
                p.setProviderVerified(false);
                hasPendingGateway = true;
            } else {
                p.setStatus(PaymentStatus.SUCCESS);
                p.setProviderVerified(pIn.paymentMethod() != PaymentMethod.UPI);
                p.setPaidAt(now);
            }
            payments.add(p);
            submittedPaymentSum = submittedPaymentSum.add(p.getAmount());
        }

        if (submittedPaymentSum.compareTo(netPayable) < 0) {
            throw ApiException.badRequest("Total payment (" + submittedPaymentSum
                    + ") is less than net payable amount (" + netPayable + ").");
        }

        BigDecimal paidNow = payments.stream()
                .filter(p -> p.getStatus() == PaymentStatus.SUCCESS)
                .map(Payment::getAmount)
                .reduce(MoneyUtil.ZERO, BigDecimal::add);

        SaleStatus initialStatus = (!hasPendingGateway && paidNow.compareTo(netPayable) >= 0)
                ? SaleStatus.COMPLETED
                : SaleStatus.PENDING_PAYMENT;

        // Deduct stock atomically with pessimistic row locking BEFORE allocating invoice number
        for (SaleItem si : saleItems) {
            if (si.getVariantId() != null) {
                inventoryService.deductForSale(storeId, si.getVariantId(), si.getQuantity(), saleId, "SALE", cashierId);
            }
        }

        String invoiceNumber = storeService.allocateNextInvoiceNumber(storeId);

        for (LineCalc lc : lines) {
            if (lc.variant == null) {
                auditService.log("MANUAL_SALE_ITEM", "SALE", saleId.toString(), null,
                        Map.of("invoiceNumber", invoiceNumber, "name", lc.itemReq.manualItemName(), "unitPrice", lc.unitPrice, "qty", lc.itemReq.quantity()));
            } else if (lc.unitPrice.compareTo(MoneyUtil.scale(lc.variant.getSellingPrice())) != 0) {
                auditService.log("BILL_PRICE_OVERRIDE", "SALE", saleId.toString(),
                        Map.of("sku", lc.variant.getSku(), "catalogPrice", lc.variant.getSellingPrice()),
                        Map.of("invoiceNumber", invoiceNumber, "sku", lc.variant.getSku(), "billedPrice", lc.unitPrice));
            }
        }

        Sale sale = new Sale();
        sale.setId(saleId);
        sale.setStoreId(storeId);
        sale.setInvoiceNumber(invoiceNumber);
        sale.setIdempotencyKey(idempotencyKey);
        sale.setCustomerId(customer != null ? customer.getId() : null);
        sale.setCashierId(cashierId);
        sale.setStatus(initialStatus);
        sale.setPricingMode(pricingMode);
        sale.setInterState(request.interState());
        sale.setGrossAmount(MoneyUtil.scale(grossAmount));
        sale.setItemDiscountAmount(MoneyUtil.scale(totalItemDiscount));
        sale.setLoyaltyDiscountPct(loyaltyPctApplied);
        sale.setLoyaltyDiscountAmount(loyaltyDiscountAmount);
        sale.setManualDiscountPct(manualPctApplied);
        sale.setManualDiscountAmount(manualDiscountAmount);
        sale.setTotalDiscountAmount(totalDiscountAmount);
        sale.setTaxableAmount(MoneyUtil.scale(totalTaxable));
        sale.setCgstAmount(MoneyUtil.scale(totalCgst));
        sale.setSgstAmount(MoneyUtil.scale(totalSgst));
        sale.setIgstAmount(MoneyUtil.scale(totalIgst));
        sale.setTotalTaxAmount(MoneyUtil.scale(totalTax));
        sale.setNetPayableAmount(MoneyUtil.scale(netPayable));
        sale.setPaidAmount(MoneyUtil.scale(paidNow));
        sale.setNotes(request.notes());
        sale.setSaleDate(now);
        sale.setCreatedAt(now);
        sale.setUpdatedAt(now);

        saleRepository.save(sale);
        saleItemRepository.saveAll(saleItems);
        paymentRepository.saveAll(payments);

        if (isManualOverride || totalBillDiscount.compareTo(BigDecimal.ZERO) > 0) {
            loyaltyService.recordDiscountHistory(
                    storeId, sale.getId(),
                    customer != null ? customer.getId() : null,
                    loyaltyEval != null ? loyaltyEval.matchedRuleId() : null,
                    eligibleLoyaltyPct, finalBillDiscountPct, totalBillDiscount,
                    isManualOverride, request.manualDiscountReason(), cashierId
            );
            if (isManualOverride) {
                auditService.log("DISCOUNT_OVERRIDE", "SALE", sale.getId().toString(),
                        Map.of("eligiblePct", eligibleLoyaltyPct),
                        Map.of("overridePct", finalBillDiscountPct, "reason", request.manualDiscountReason()));
            }
        }

        if (initialStatus == SaleStatus.COMPLETED) {
            invoiceService.createSnapshotInvoice(sale, saleItems, payments, settings);
            if (customer != null) {
                customerService.recordCompletedSaleVisit(storeId, customer.getId(),
                        sale.getNetPayableAmount(), sale.getTotalDiscountAmount(), now);
            }
        }

        return buildSaleDto(sale);
    }

    @Transactional(readOnly = true)
    public PageResponse<SaleDto> listSales(SaleStatus status, OffsetDateTime from, OffsetDateTime to,
                                           String search, int page, int size) {
        UUID storeId = SecurityUtils.currentStoreId();
        String q = (search == null || search.isBlank()) ? null : search.trim();
        Page<Sale> salesPage = saleRepository.searchSales(storeId, status, from, to, q, PageRequest.of(page, Math.min(size, 100)));
        return PageResponse.from(salesPage.map(this::buildSaleDto));
    }

    @Transactional(readOnly = true)
    public SaleDto getSale(UUID id) {
        UUID storeId = SecurityUtils.currentStoreId();
        Sale sale = saleRepository.findByIdAndStoreId(id, storeId)
                .orElseThrow(() -> ApiException.notFound("Sale not found"));
        return buildSaleDto(sale);
    }

    @Transactional(readOnly = true)
    public SaleDto getByInvoiceNumber(String invoiceNumber) {
        UUID storeId = SecurityUtils.currentStoreId();
        Sale sale = saleRepository.findByStoreIdAndInvoiceNumberIgnoreCase(storeId, invoiceNumber.trim())
                .orElseThrow(() -> ApiException.notFound("Sale not found for invoice: " + invoiceNumber));
        return buildSaleDto(sale);
    }

    @Transactional
    public SaleDto cancelSale(UUID id, CancelSaleRequest request) {
        UUID storeId = SecurityUtils.currentStoreId();
        UUID userId = SecurityUtils.currentUserId();
        Sale sale = saleRepository.findByIdAndStoreId(id, storeId)
                .orElseThrow(() -> ApiException.notFound("Sale not found"));

        if (sale.getStatus() == SaleStatus.CANCELLED) {
            throw ApiException.conflict("Sale is already cancelled.");
        }
        if (sale.getStatus() == SaleStatus.RETURNED || sale.getStatus() == SaleStatus.PARTIALLY_RETURNED) {
            throw ApiException.conflict("Cannot cancel a sale with processed returns.");
        }

        SaleStatus prevStatus = sale.getStatus();
        OffsetDateTime now = OffsetDateTime.now();
        sale.setStatus(SaleStatus.CANCELLED);
        sale.setCancelReason(request.reason().trim());
        sale.setCancelledBy(userId);
        sale.setCancelledAt(now);
        sale.setUpdatedAt(now);
        saleRepository.save(sale);

        List<SaleItem> items = saleItemRepository.findBySaleId(sale.getId());
        for (SaleItem item : items) {
            if (item.getVariantId() != null) {
                inventoryService.restockFromReturnOrCancel(
                        storeId, item.getVariantId(), item.getQuantity(),
                        MovementType.ADJUSTMENT, "SALE_CANCEL", sale.getId(),
                        "Cancelled invoice " + sale.getInvoiceNumber() + ": " + request.reason(), userId
                );
            }
        }

        List<Payment> payments = paymentRepository.findBySaleIdOrderByCreatedAtAsc(sale.getId());
        for (Payment p : payments) {
            if (p.getStatus() == PaymentStatus.SUCCESS) {
                p.setStatus(PaymentStatus.REFUNDED);
                paymentRepository.save(p);
            } else if (p.getStatus() == PaymentStatus.PENDING) {
                p.setStatus(PaymentStatus.FAILED);
                paymentRepository.save(p);
            }
        }

        auditService.log("SALE_CANCELLED", "SALE", sale.getId().toString(),
                Map.of("status", prevStatus, "invoiceNumber", sale.getInvoiceNumber()),
                Map.of("status", SaleStatus.CANCELLED, "reason", request.reason()));
        return buildSaleDto(sale);
    }

    @Transactional(readOnly = true)
    public List<SaleDto> getCustomerPurchaseHistory(UUID customerId) {
        UUID storeId = SecurityUtils.currentStoreId();
        customerRepository.findByIdAndStoreId(customerId, storeId)
                .orElseThrow(() -> ApiException.notFound("Customer not found"));
        return saleRepository.findByStoreIdAndCustomerIdOrderBySaleDateDesc(storeId, customerId)
                .stream()
                .map(this::buildSaleDto)
                .toList();
    }

    public SaleDto buildSaleDto(Sale sale) {
        Customer customer = sale.getCustomerId() != null
                ? customerRepository.findById(sale.getCustomerId()).orElse(null)
                : null;
        List<SaleItemDto> items = saleItemRepository.findBySaleId(sale.getId()).stream()
                .map(SaleItemDto::from).toList();
        List<PaymentDto> payments = paymentRepository.findBySaleIdOrderByCreatedAtAsc(sale.getId()).stream()
                .map(PaymentDto::from).toList();
        UUID invoiceId = invoiceRepository.findBySaleIdAndStoreId(sale.getId(), sale.getStoreId())
                .map(Invoice::getId)
                .orElse(null);

        return new SaleDto(
                sale.getId(),
                sale.getInvoiceNumber(),
                sale.getIdempotencyKey(),
                sale.getCustomerId(),
                customer != null ? customer.getName() : null,
                customer != null ? customer.getMobileNumber() : null,
                sale.getCashierId(),
                sale.getStatus(),
                sale.getPricingMode(),
                sale.isInterState(),
                sale.getGrossAmount(),
                sale.getItemDiscountAmount(),
                sale.getLoyaltyDiscountPct(),
                sale.getLoyaltyDiscountAmount(),
                sale.getManualDiscountPct(),
                sale.getManualDiscountAmount(),
                sale.getTotalDiscountAmount(),
                sale.getTaxableAmount(),
                sale.getCgstAmount(),
                sale.getSgstAmount(),
                sale.getIgstAmount(),
                sale.getTotalTaxAmount(),
                sale.getNetPayableAmount(),
                sale.getPaidAmount(),
                invoiceId,
                sale.getNotes(),
                sale.getSaleDate(),
                items,
                payments
        );
    }

    private record LineCalc(
            Product product,
            ProductVariant variant,
            SaleItemRequest itemReq,
            BigDecimal unitPrice,
            BigDecimal lineGross,
            BigDecimal itemDisc,
            BigDecimal afterItemDisc
    ) {}
}
