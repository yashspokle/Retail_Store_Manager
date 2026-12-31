package com.ethnicretail.invoice;

import com.ethnicretail.auth.User;
import com.ethnicretail.auth.UserRepository;
import com.ethnicretail.billing.Sale;
import com.ethnicretail.billing.SaleItem;
import com.ethnicretail.common.ApiException;
import com.ethnicretail.customer.Customer;
import com.ethnicretail.customer.CustomerRepository;
import com.ethnicretail.invoice.InvoiceDtos.*;
import com.ethnicretail.payment.Payment;
import com.ethnicretail.security.SecurityUtils;
import com.ethnicretail.store.StoreSettings;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class InvoiceService {

    private final InvoiceRepository invoiceRepository;
    private final UserRepository userRepository;
    private final CustomerRepository customerRepository;
    private final InvoicePdfService pdfService;
    private final ObjectMapper objectMapper;
    private final Path invoicesStorageDir;

    public InvoiceService(InvoiceRepository invoiceRepository,
                          UserRepository userRepository,
                          CustomerRepository customerRepository,
                          InvoicePdfService pdfService,
                          ObjectMapper objectMapper,
                          @Value("${app.storage.invoices-dir:./storage/invoices}") String invoicesDir) {
        this.invoiceRepository = invoiceRepository;
        this.userRepository = userRepository;
        this.customerRepository = customerRepository;
        this.pdfService = pdfService;
        this.objectMapper = objectMapper;
        this.invoicesStorageDir = Path.of(invoicesDir);
    }

    @Transactional
    public Invoice createSnapshotInvoice(Sale sale, List<SaleItem> items, List<Payment> payments, StoreSettings settings) {
        OffsetDateTime now = OffsetDateTime.now();
        String cashierName = userRepository.findById(sale.getCashierId())
                .map(User::getFullName)
                .orElse("Cashier");

        Customer customer = sale.getCustomerId() != null
                ? customerRepository.findById(sale.getCustomerId()).orElse(null)
                : null;

        InvoiceSnapshot snapshot = new InvoiceSnapshot(
                sale.getInvoiceNumber(),
                sale.getSaleDate(),
                settings.getShopName(),
                settings.getTagline(),
                settings.getAddress(),
                settings.getPhone(),
                settings.getEmail(),
                settings.isGstEnabled(),
                settings.getGstin(),
                sale.getPricingMode().name(),
                sale.isInterState(),
                cashierName,
                customer != null ? customer.getName() : "Walk-in Customer",
                customer != null ? customer.getMobileNumber() : null,
                customer != null ? customer.getAddress() : null,
                items.stream().map(i -> new InvoiceSnapshotItem(
                        i.getProductNameSnapshot(),
                        i.getSkuSnapshot(),
                        i.getColourSnapshot(),
                        i.getSizeSnapshot(),
                        i.getHsnSnapshot(),
                        i.getQuantity(),
                        i.getUnitPriceSnapshot(),
                        i.getItemDiscountAmount(),
                        i.getGstRateSnapshot(),
                        i.getTaxableAmount(),
                        i.getCgstAmount(),
                        i.getSgstAmount(),
                        i.getIgstAmount(),
                        i.getTotalTaxAmount(),
                        i.getLineTotal()
                )).toList(),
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
                IndianCurrencyWords.convert(sale.getNetPayableAmount()),
                payments.stream().map(p -> new InvoiceSnapshotPayment(
                        p.getPaymentMethod().name(),
                        p.getAmount(),
                        p.getStatus().name(),
                        p.getTransactionReference()
                )).toList(),
                settings.getReturnPolicy(),
                settings.getTermsAndConditions(),
                settings.getReceiptFooterMessage()
        );

        String json;
        try {
            json = objectMapper.writeValueAsString(snapshot);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize invoice snapshot", e);
        }

        Invoice invoice = new Invoice();
        invoice.setId(UUID.randomUUID());
        invoice.setStoreId(sale.getStoreId());
        invoice.setSaleId(sale.getId());
        invoice.setInvoiceNumber(sale.getInvoiceNumber());
        invoice.setSnapshotJson(json);
        invoice.setReprintCount(0);
        invoice.setIssuedAt(sale.getSaleDate());
        invoice.setCreatedAt(now);

        // Persist PDF snapshot to local object storage path (non-fatal if disk is read-only)
        try {
            Files.createDirectories(invoicesStorageDir);
            Path target = invoicesStorageDir.resolve(sale.getInvoiceNumber() + "-A4.pdf");
            Files.write(target, pdfService.renderPdf(snapshot, InvoiceFormat.A4));
            invoice.setObjectStoragePath(target.toString());
        } catch (IOException ignored) {
            // Snapshot JSON in DB guarantees identical reprints even if file cache isn't writable
        }

        return invoiceRepository.save(invoice);
    }

    @Transactional(readOnly = true)
    public InvoiceDto getInvoice(UUID id) {
        UUID storeId = SecurityUtils.currentStoreId();
        Invoice inv = invoiceRepository.findByIdAndStoreId(id, storeId)
                .orElseThrow(() -> ApiException.notFound("Invoice not found"));
        return toDto(inv);
    }

    @Transactional(readOnly = true)
    public InvoiceDto getBySaleId(UUID saleId) {
        UUID storeId = SecurityUtils.currentStoreId();
        Invoice inv = invoiceRepository.findBySaleIdAndStoreId(saleId, storeId)
                .orElseThrow(() -> ApiException.notFound("Invoice not yet issued for sale " + saleId));
        return toDto(inv);
    }

    @Transactional
    public byte[] generatePdf(UUID id, InvoiceFormat format) {
        UUID storeId = SecurityUtils.currentStoreId();
        Invoice inv = invoiceRepository.findByIdAndStoreId(id, storeId)
                .orElseThrow(() -> ApiException.notFound("Invoice not found"));

        inv.setReprintCount(inv.getReprintCount() + 1);
        invoiceRepository.save(inv);

        InvoiceSnapshot snapshot = parseSnapshot(inv.getSnapshotJson());
        return pdfService.renderPdf(snapshot, format);
    }

    private InvoiceDto toDto(Invoice inv) {
        return new InvoiceDto(
                inv.getId(),
                inv.getSaleId(),
                inv.getInvoiceNumber(),
                inv.getReprintCount(),
                inv.getIssuedAt(),
                parseSnapshot(inv.getSnapshotJson())
        );
    }

    private InvoiceSnapshot parseSnapshot(String json) {
        try {
            return objectMapper.readValue(json, InvoiceSnapshot.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Corrupted invoice snapshot JSON", e);
        }
    }
}
