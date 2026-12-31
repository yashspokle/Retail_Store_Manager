package com.ethnicretail;

import com.ethnicretail.barcode.Barcode.BarcodeType;
import com.ethnicretail.billing.BillingDtos.*;
import com.ethnicretail.customer.CustomerDtos.CreateCustomerRequest;
import com.ethnicretail.loyalty.LoyaltyDtos.LoyaltyRuleRequest;
import com.ethnicretail.payment.Payment.PaymentMethod;
import com.ethnicretail.payment.Payment.PaymentStatus;
import com.ethnicretail.payment.PaymentDtos.UpiCallbackRequest;
import com.ethnicretail.payment.PaymentService;
import com.ethnicretail.product.CategoryRepository;
import com.ethnicretail.product.ProductDtos.CreateProductRequest;
import com.ethnicretail.product.ProductDtos.CreateVariantRequest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class BillingIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private CategoryRepository categoryRepository;

    @Value("${app.payment.upi-webhook-secret}")
    private String upiSecret;

    private UUID createVariant(String sku, String price, int stock) throws Exception {
        UUID catId = categoryRepository.findByStoreIdOrderByDisplayOrderAscNameAsc(defaultStoreId).get(0).getId();
        var req = new CreateProductRequest(
                catId, "Silk Kurta " + sku, "Brand", "Desc", "Silk", "6204", null, true,
                List.of(new CreateVariantRequest(sku, "Gold", "M", "D1",
                        new BigDecimal("500.00"), new BigDecimal(price), new BigDecimal("5.00"),
                        false, stock, 2, null, BarcodeType.CODE_128))
        );
        var res = mockMvc.perform(post("/api/v1/products")
                        .header("Authorization", "Bearer " + ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();
        return UUID.fromString(objectMapper.readTree(res.getResponse().getContentAsString())
                .get("variants").get(0).get("id").asText());
    }

    private UUID createCustomer(String name, String mobile) throws Exception {
        var res = mockMvc.perform(post("/api/v1/customers")
                        .header("Authorization", "Bearer " + cashierToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateCustomerRequest(name, mobile, null, null))))
                .andExpect(status().isCreated())
                .andReturn();
        return UUID.fromString(objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asText());
    }

    @Test
    void singleAndSplitPaymentBillingIdempotencyAndPdfGeneration() throws Exception {
        UUID v1 = createVariant("BILL-V1", "1000.00", 10);
        UUID v2 = createVariant("BILL-V2", "2000.00", 5);

        String idemKey = "idem-" + UUID.randomUUID();
        var saleReq = new CreateSaleRequest(
                idemKey, null, false, null, null, "Test split bill",
                List.of(
                        new SaleItemRequest(v1, 1, BigDecimal.ZERO, null),
                        new SaleItemRequest(v2, 1, BigDecimal.ZERO, null)
                ),
                List.of(
                        new PaymentInput(PaymentMethod.CASH, new BigDecimal("1000.00"), null, null, false, false),
                        new PaymentInput(PaymentMethod.UPI, new BigDecimal("2000.00"), "UPI-REF-123", "PhonePe", false, false)
                )
        );

        var res1 = mockMvc.perform(post("/api/v1/sales")
                        .header("Authorization", "Bearer " + cashierToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(saleReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status", is("COMPLETED")))
                .andExpect(jsonPath("$.netPayableAmount", is(3000.00)))
                .andExpect(jsonPath("$.payments", hasSize(2)))
                .andReturn();

        JsonNode saleNode = objectMapper.readTree(res1.getResponse().getContentAsString());
        String saleId = saleNode.get("id").asText();
        String invoiceId = saleNode.get("invoiceId").asText();

        // Duplicate request with same idempotencyKey returns identical sale without deducting stock again
        mockMvc.perform(post("/api/v1/sales")
                        .header("Authorization", "Bearer " + cashierToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(saleReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", is(saleId)));

        mockMvc.perform(get("/api/v1/inventory/" + v1)
                        .header("Authorization", "Bearer " + cashierToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantityOnHand", is(9)));

        // Verify A4 and 80mm thermal PDFs generate cleanly
        mockMvc.perform(get("/api/v1/invoices/" + invoiceId + "/pdf?format=A4")
                        .header("Authorization", "Bearer " + cashierToken()))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));

        mockMvc.perform(get("/api/v1/invoices/" + invoiceId + "/pdf?format=THERMAL_80MM")
                        .header("Authorization", "Bearer " + cashierToken()))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));
    }

    @Test
    void loyaltyDiscountAndManualOverrideAuthorization() throws Exception {
        // Owner configures 10% loyalty discount for >=1 completed visit
        var ruleReq = new LoyaltyRuleRequest("2nd Visit 10%", 1, 1, new BigDecimal("10.00"), true, null, null, 1);
        mockMvc.perform(post("/api/v1/loyalty-rules")
                        .header("Authorization", "Bearer " + ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ruleReq)))
                .andExpect(status().isCreated());

        UUID v1 = createVariant("LOY-V1", "1000.00", 10);
        UUID custId = createCustomer("Meera", "9876500001");

        // 1st visit: 0% discount
        var firstSale = new CreateSaleRequest(
                "loy-1-" + UUID.randomUUID(), custId, false, null, null, null,
                List.of(new SaleItemRequest(v1, 1, BigDecimal.ZERO, null)),
                List.of(new PaymentInput(PaymentMethod.CASH, new BigDecimal("1000.00"), null, null, false, false))
        );
        mockMvc.perform(post("/api/v1/sales")
                        .header("Authorization", "Bearer " + cashierToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(firstSale)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.loyaltyDiscountPct", is(0.00)))
                .andExpect(jsonPath("$.netPayableAmount", is(1000.00)));

        // 2nd visit: backend automatically applies 10% loyalty discount -> 900.00
        var secondSale = new CreateSaleRequest(
                "loy-2-" + UUID.randomUUID(), custId, false, null, null, null,
                List.of(new SaleItemRequest(v1, 1, BigDecimal.ZERO, null)),
                List.of(new PaymentInput(PaymentMethod.CASH, new BigDecimal("900.00"), null, null, false, false))
        );
        mockMvc.perform(post("/api/v1/sales")
                        .header("Authorization", "Bearer " + cashierToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(secondSale)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.loyaltyDiscountPct", is(10.00)))
                .andExpect(jsonPath("$.netPayableAmount", is(900.00)));

        // Cashier cannot apply manual override -> 403
        var cashierManual = new CreateSaleRequest(
                "man-cash-" + UUID.randomUUID(), custId, false, new BigDecimal("25.00"), "VIP", null,
                List.of(new SaleItemRequest(v1, 1, BigDecimal.ZERO, null)),
                List.of(new PaymentInput(PaymentMethod.CASH, new BigDecimal("750.00"), null, null, false, false))
        );
        mockMvc.perform(post("/api/v1/sales")
                        .header("Authorization", "Bearer " + cashierToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cashierManual)))
                .andExpect(status().isForbidden());

        // Owner applies 25% manual override -> 750.00
        mockMvc.perform(post("/api/v1/sales")
                        .header("Authorization", "Bearer " + ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cashierManual)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.manualDiscountPct", is(25.00)))
                .andExpect(jsonPath("$.netPayableAmount", is(750.00)));
    }

    @Test
    void failedPaymentAndInsufficientStockDoNotCorruptInventoryOrLoyalty() throws Exception {
        UUID v1 = createVariant("FAIL-V1", "500.00", 2);
        UUID custId = createCustomer("Kavita", "9876500002");

        // Failed payment -> rolls back
        var failReq = new CreateSaleRequest(
                "fail-" + UUID.randomUUID(), custId, false, null, null, null,
                List.of(new SaleItemRequest(v1, 1, BigDecimal.ZERO, null)),
                List.of(new PaymentInput(PaymentMethod.CARD, new BigDecimal("500.00"), null, null, false, true))
        );
        mockMvc.perform(post("/api/v1/sales")
                        .header("Authorization", "Bearer " + cashierToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(failReq)))
                .andExpect(status().isBadRequest());

        // Stock and completed visits remain untouched
        mockMvc.perform(get("/api/v1/inventory/" + v1)
                        .header("Authorization", "Bearer " + cashierToken()))
                .andExpect(jsonPath("$.quantityOnHand", is(2)));
        mockMvc.perform(get("/api/v1/customers/" + custId)
                        .header("Authorization", "Bearer " + cashierToken()))
                .andExpect(jsonPath("$.completedVisits", is(0)));

        // Insufficient stock -> 409
        var overReq = new CreateSaleRequest(
                "over-" + UUID.randomUUID(), custId, false, null, null, null,
                List.of(new SaleItemRequest(v1, 5, BigDecimal.ZERO, null)),
                List.of(new PaymentInput(PaymentMethod.CASH, new BigDecimal("2500.00"), null, null, false, false))
        );
        mockMvc.perform(post("/api/v1/sales")
                        .header("Authorization", "Bearer " + cashierToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(overReq)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", is("INSUFFICIENT_STOCK")));
    }

    @Test
    void upiCallbackRequiresValidHmacAndCompletesPendingSale() throws Exception {
        UUID v1 = createVariant("UPI-V1", "1200.00", 4);
        UUID custId = createCustomer("Priya", "9876500003");

        var pendingReq = new CreateSaleRequest(
                "upi-pending-" + UUID.randomUUID(), custId, false, null, null, null,
                List.of(new SaleItemRequest(v1, 1, BigDecimal.ZERO, null)),
                List.of(new PaymentInput(PaymentMethod.UPI, new BigDecimal("1200.00"), null, "Razorpay", true, false))
        );
        var res = mockMvc.perform(post("/api/v1/sales")
                        .header("Authorization", "Bearer " + cashierToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(pendingReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status", is("PENDING_PAYMENT")))
                .andReturn();

        JsonNode node = objectMapper.readTree(res.getResponse().getContentAsString());
        String saleId = node.get("id").asText();
        UUID paymentId = UUID.fromString(node.get("payments").get(0).get("id").asText());

        // Pending sale must NOT increment completed visits yet
        mockMvc.perform(get("/api/v1/customers/" + custId)
                        .header("Authorization", "Bearer " + cashierToken()))
                .andExpect(jsonPath("$.completedVisits", is(0)));

        var cbReq = new UpiCallbackRequest(paymentId, "UTR987654321", PaymentStatus.SUCCESS, new BigDecimal("1200.00"), "Razorpay");

        // Invalid signature rejected
        mockMvc.perform(post("/api/v1/payments/upi/callback")
                        .header("X-Signature", "bad-signature")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cbReq)))
                .andExpect(status().isUnauthorized());

        // Valid HMAC signature completes sale, issues invoice, increments visit
        String payload = paymentId + "|UTR987654321|SUCCESS|1200.00";
        String validSig = PaymentService.hmacSha256Hex(upiSecret, payload);
        mockMvc.perform(post("/api/v1/payments/upi/callback")
                        .header("X-Signature", validSig)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cbReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("SUCCESS")))
                .andExpect(jsonPath("$.providerVerified", is(true)));

        mockMvc.perform(get("/api/v1/sales/" + saleId)
                        .header("Authorization", "Bearer " + cashierToken()))
                .andExpect(jsonPath("$.status", is("COMPLETED")))
                .andExpect(jsonPath("$.invoiceId", notNullValue()));

        mockMvc.perform(get("/api/v1/customers/" + custId)
                        .header("Authorization", "Bearer " + cashierToken()))
                .andExpect(jsonPath("$.completedVisits", is(1)));
    }

    @Test
    void manualUnbarcodedItemAndOwnerPriceOverrideBilling() throws Exception {
        UUID v1 = createVariant("OVR-V1", "2000.00", 5);

        // Cashier cannot override a barcoded variant's selling price -> 403
        var cashierOverrideReq = new CreateSaleRequest(
                "cash-ovr-" + UUID.randomUUID(), null, false, null, null, null,
                List.of(new SaleItemRequest(v1, 1, BigDecimal.ZERO, null, null, new BigDecimal("1800.00"), null, null)),
                List.of(new PaymentInput(PaymentMethod.CASH, new BigDecimal("1800.00"), null, null, false, false))
        );
        mockMvc.perform(post("/api/v1/sales")
                        .header("Authorization", "Bearer " + cashierToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cashierOverrideReq)))
                .andExpect(status().isForbidden());

        // Cashier CAN bill an unbarcoded manual item with name + price
        var manualReq = new CreateSaleRequest(
                "man-item-" + UUID.randomUUID(), null, false, null, null, null,
                List.of(new SaleItemRequest(null, 2, BigDecimal.ZERO, null, "Blouse Stitching", new BigDecimal("450.00"), BigDecimal.ZERO, null)),
                List.of(new PaymentInput(PaymentMethod.CASH, new BigDecimal("900.00"), null, null, false, false))
        );
        mockMvc.perform(post("/api/v1/sales")
                        .header("Authorization", "Bearer " + cashierToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(manualReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status", is("COMPLETED")))
                .andExpect(jsonPath("$.netPayableAmount", is(900.00)))
                .andExpect(jsonPath("$.items[0].productName", is("Blouse Stitching")))
                .andExpect(jsonPath("$.items[0].sku", is("MANUAL")));

        // Owner CAN override a barcoded variant's price + combine with a manual item
        var ownerComboReq = new CreateSaleRequest(
                "own-combo-" + UUID.randomUUID(), null, false, null, null, null,
                List.of(
                        new SaleItemRequest(v1, 1, BigDecimal.ZERO, null, null, new BigDecimal("1750.00"), null, null),
                        new SaleItemRequest(null, 1, BigDecimal.ZERO, null, "Fall & Pico", new BigDecimal("150.00"), BigDecimal.ZERO, null)
                ),
                List.of(new PaymentInput(PaymentMethod.CASH, new BigDecimal("1900.00"), null, null, false, false))
        );
        mockMvc.perform(post("/api/v1/sales")
                        .header("Authorization", "Bearer " + ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ownerComboReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.netPayableAmount", is(1900.00)))
                .andExpect(jsonPath("$.items", hasSize(2)));
    }
}
