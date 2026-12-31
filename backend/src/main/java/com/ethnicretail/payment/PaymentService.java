package com.ethnicretail.payment;

import com.ethnicretail.audit.AuditService;
import com.ethnicretail.billing.BillingDtos.PaymentDto;
import com.ethnicretail.billing.Sale;
import com.ethnicretail.billing.Sale.SaleStatus;
import com.ethnicretail.billing.SaleItem;
import com.ethnicretail.billing.SaleItemRepository;
import com.ethnicretail.billing.SaleRepository;
import com.ethnicretail.common.ApiException;
import com.ethnicretail.common.MoneyUtil;
import com.ethnicretail.customer.CustomerService;
import com.ethnicretail.inventory.InventoryMovement.MovementType;
import com.ethnicretail.inventory.InventoryService;
import com.ethnicretail.invoice.InvoiceRepository;
import com.ethnicretail.invoice.InvoiceService;
import com.ethnicretail.payment.Payment.PaymentMethod;
import com.ethnicretail.payment.Payment.PaymentStatus;
import com.ethnicretail.payment.PaymentDtos.AddPaymentRequest;
import com.ethnicretail.payment.PaymentDtos.UpiCallbackRequest;
import com.ethnicretail.security.SecurityUtils;
import com.ethnicretail.store.StoreService;
import com.ethnicretail.store.StoreSettings;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final SaleRepository saleRepository;
    private final SaleItemRepository saleItemRepository;
    private final InvoiceRepository invoiceRepository;
    private final StoreService storeService;
    private final InvoiceService invoiceService;
    private final CustomerService customerService;
    private final InventoryService inventoryService;
    private final AuditService auditService;
    private final String upiWebhookSecret;

    public PaymentService(PaymentRepository paymentRepository,
                          SaleRepository saleRepository,
                          SaleItemRepository saleItemRepository,
                          InvoiceRepository invoiceRepository,
                          StoreService storeService,
                          InvoiceService invoiceService,
                          CustomerService customerService,
                          InventoryService inventoryService,
                          AuditService auditService,
                          @Value("${app.payment.upi-webhook-secret:}") String upiWebhookSecret) {
        this.paymentRepository = paymentRepository;
        this.saleRepository = saleRepository;
        this.saleItemRepository = saleItemRepository;
        this.invoiceRepository = invoiceRepository;
        this.storeService = storeService;
        this.invoiceService = invoiceService;
        this.customerService = customerService;
        this.inventoryService = inventoryService;
        this.auditService = auditService;
        this.upiWebhookSecret = upiWebhookSecret;
    }

    @Transactional(readOnly = true)
    public List<PaymentDto> listSalePayments(UUID saleId) {
        UUID storeId = SecurityUtils.currentStoreId();
        saleRepository.findByIdAndStoreId(saleId, storeId)
                .orElseThrow(() -> ApiException.notFound("Sale not found"));
        return paymentRepository.findBySaleIdOrderByCreatedAtAsc(saleId)
                .stream()
                .map(PaymentDto::from)
                .toList();
    }

    @Transactional
    public PaymentDto addPayment(UUID saleId, AddPaymentRequest request) {
        UUID storeId = SecurityUtils.currentStoreId();
        Sale sale = saleRepository.findByIdAndStoreId(saleId, storeId)
                .orElseThrow(() -> ApiException.notFound("Sale not found"));

        if (sale.getStatus() == SaleStatus.CANCELLED) {
            throw ApiException.conflict("Cannot record payment for a cancelled sale.");
        }

        StoreSettings settings = storeService.getSettingsEntity(storeId);
        if (request.paymentMethod() == PaymentMethod.CREDIT && !settings.isCreditPaymentEnabled()) {
            throw ApiException.badRequest("CREDIT payment is disabled in store settings.");
        }

        OffsetDateTime now = OffsetDateTime.now();
        Payment payment = new Payment();
        payment.setId(UUID.randomUUID());
        payment.setStoreId(storeId);
        payment.setSaleId(sale.getId());
        payment.setPaymentMethod(request.paymentMethod());
        payment.setAmount(MoneyUtil.scale(request.amount()));
        payment.setStatus(PaymentStatus.SUCCESS);
        payment.setTransactionReference(request.transactionReference());
        payment.setProviderName(request.providerName());
        payment.setProviderVerified(request.paymentMethod() != PaymentMethod.UPI);
        payment.setPaidAt(now);
        payment.setCreatedBy(SecurityUtils.currentUserId());
        payment.setCreatedAt(now);
        Payment saved = paymentRepository.save(payment);

        recomputePaidAndCompleteIfReady(sale, settings, now);
        return PaymentDto.from(saved);
    }

    @Transactional
    public PaymentDto verifyUpiCallback(UpiCallbackRequest request, String signatureHeader) {
        if (upiWebhookSecret == null || upiWebhookSecret.isBlank()) {
            throw ApiException.unauthorized("UPI webhook verification secret is not configured.");
        }
        String payload = request.paymentId() + "|" + request.transactionReference() + "|"
                + request.status().name() + "|" + MoneyUtil.scale(request.amount()).toPlainString();
        String expectedSig = hmacSha256Hex(upiWebhookSecret, payload);

        if (signatureHeader == null || !MessageDigest.isEqual(
                expectedSig.getBytes(StandardCharsets.UTF_8),
                signatureHeader.trim().toLowerCase().getBytes(StandardCharsets.UTF_8))) {
            auditService.recordAuthAttempt(null, null, "UPI_WEBHOOK", "UPI_CALLBACK_INVALID_SIG",
                    false, null, "Invalid signature for payment " + request.paymentId());
            throw ApiException.unauthorized("Invalid payment provider callback signature.");
        }

        Payment payment = paymentRepository.findById(request.paymentId())
                .orElseThrow(() -> ApiException.notFound("Payment not found"));

        if (payment.getAmount().compareTo(MoneyUtil.scale(request.amount())) != 0) {
            throw ApiException.badRequest("Callback amount does not match payment amount.");
        }

        Sale sale = saleRepository.findById(payment.getSaleId())
                .orElseThrow(() -> ApiException.notFound("Sale not found"));

        OffsetDateTime now = OffsetDateTime.now();
        payment.setTransactionReference(request.transactionReference());
        if (request.providerName() != null) {
            payment.setProviderName(request.providerName());
        }

        if (request.status() == PaymentStatus.SUCCESS) {
            payment.setStatus(PaymentStatus.SUCCESS);
            payment.setProviderVerified(true);
            payment.setPaidAt(now);
            paymentRepository.save(payment);
            StoreSettings settings = storeService.getSettingsEntity(sale.getStoreId());
            recomputePaidAndCompleteIfReady(sale, settings, now);
        } else if (request.status() == PaymentStatus.FAILED) {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setProviderVerified(true);
            paymentRepository.save(payment);

            if (sale.getStatus() == SaleStatus.PENDING_PAYMENT) {
                sale.setStatus(SaleStatus.CANCELLED);
                sale.setCancelReason("UPI payment failed via provider callback");
                sale.setCancelledAt(now);
                sale.setUpdatedAt(now);
                saleRepository.save(sale);

                for (SaleItem item : saleItemRepository.findBySaleId(sale.getId())) {
                    if (item.getVariantId() != null) {
                        inventoryService.restockFromReturnOrCancel(
                                sale.getStoreId(), item.getVariantId(), item.getQuantity(),
                                MovementType.ADJUSTMENT, "PAYMENT_FAILED", sale.getId(),
                                "UPI payment failed for " + sale.getInvoiceNumber(), sale.getCashierId()
                        );
                    }
                }
            }
        }

        auditService.log("UPI_CALLBACK_PROCESSED", "PAYMENT", payment.getId().toString(), null,
                Map.of("status", payment.getStatus(), "ref", request.transactionReference()));
        return PaymentDto.from(payment);
    }

    private void recomputePaidAndCompleteIfReady(Sale sale, StoreSettings settings, OffsetDateTime now) {
        List<Payment> allPayments = paymentRepository.findBySaleIdOrderByCreatedAtAsc(sale.getId());
        BigDecimal paid = allPayments.stream()
                .filter(p -> p.getStatus() == PaymentStatus.SUCCESS)
                .map(Payment::getAmount)
                .reduce(MoneyUtil.ZERO, BigDecimal::add);

        sale.setPaidAmount(MoneyUtil.scale(paid));
        boolean wasPending = sale.getStatus() == SaleStatus.PENDING_PAYMENT;
        if (wasPending && paid.compareTo(sale.getNetPayableAmount()) >= 0) {
            sale.setStatus(SaleStatus.COMPLETED);
            sale.setUpdatedAt(now);
            saleRepository.save(sale);

            if (invoiceRepository.findBySaleIdAndStoreId(sale.getId(), sale.getStoreId()).isEmpty()) {
                List<SaleItem> items = saleItemRepository.findBySaleId(sale.getId());
                invoiceService.createSnapshotInvoice(sale, items, allPayments, settings);
            }
            if (sale.getCustomerId() != null) {
                customerService.recordCompletedSaleVisit(sale.getStoreId(), sale.getCustomerId(),
                        sale.getNetPayableAmount(), sale.getTotalDiscountAmount(), now);
            }
        } else {
            sale.setUpdatedAt(now);
            saleRepository.save(sale);
        }
    }

    public static String hmacSha256Hex(String secret, String message) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] raw = mac.doFinal(message.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(raw);
        } catch (Exception e) {
            throw new IllegalStateException("HMAC-SHA256 computation failed", e);
        }
    }
}
