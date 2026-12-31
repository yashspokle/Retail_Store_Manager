package com.ethnicretail;

import com.ethnicretail.barcode.Barcode.BarcodeType;
import com.ethnicretail.billing.BillingDtos.*;
import com.ethnicretail.payment.Payment.PaymentMethod;
import com.ethnicretail.product.CategoryRepository;
import com.ethnicretail.product.ProductDtos.CreateProductRequest;
import com.ethnicretail.product.ProductDtos.CreateVariantRequest;
import com.ethnicretail.returns.ReturnDtos.CreateReturnRequest;
import com.ethnicretail.returns.ReturnDtos.ReturnItemRequest;
import com.ethnicretail.returns.SalesReturnItem.StockCondition;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ReportingIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private CategoryRepository categoryRepository;

    @Test
    void dailyWeeklyMonthlyYearlyReportsAndRefundAccounting() throws Exception {
        UUID catId = categoryRepository.findByStoreIdOrderByDisplayOrderAscNameAsc(defaultStoreId).get(0).getId();
        var prodReq = new CreateProductRequest(
                catId, "Report Saree", "Brand", "Desc", "Silk", "5007", null, true,
                List.of(new CreateVariantRequest("REP-V1", "Gold", "Free", "D1",
                        new BigDecimal("1000.00"), new BigDecimal("2000.00"), new BigDecimal("5.00"),
                        false, 10, 2, null, BarcodeType.CODE_128))
        );
        var pRes = mockMvc.perform(post("/api/v1/products")
                        .header("Authorization", "Bearer " + ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(prodReq)))
                .andExpect(status().isCreated())
                .andReturn();
        UUID variantId = UUID.fromString(objectMapper.readTree(pRes.getResponse().getContentAsString())
                .get("variants").get(0).get("id").asText());

        var saleReq = new CreateSaleRequest(
                "rep-sale-" + UUID.randomUUID(), null, false, null, null, null,
                List.of(new SaleItemRequest(variantId, 2, BigDecimal.ZERO, null)),
                List.of(
                        new PaymentInput(PaymentMethod.CASH, new BigDecimal("1500.00"), null, null, false, false),
                        new PaymentInput(PaymentMethod.UPI, new BigDecimal("2500.00"), "UPI-999", "GPay", false, false)
                )
        );
        var sRes = mockMvc.perform(post("/api/v1/sales")
                        .header("Authorization", "Bearer " + cashierToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(saleReq)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode saleNode = objectMapper.readTree(sRes.getResponse().getContentAsString());
        UUID saleId = UUID.fromString(saleNode.get("id").asText());
        UUID saleItemId = UUID.fromString(saleNode.get("items").get(0).get("id").asText());

        // Process return of 1 unit (2000.00 refund)
        var retReq = new CreateReturnRequest(saleId, PaymentMethod.CASH, "Customer exchange",
                List.of(new ReturnItemRequest(saleItemId, 1, StockCondition.RESALABLE, true, null)));
        mockMvc.perform(post("/api/v1/returns")
                        .header("Authorization", "Bearer " + ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(retReq)))
                .andExpect(status().isCreated());

        LocalDate today = LocalDate.now(ZoneId.of("Asia/Kolkata"));
        String owner = ownerToken();

        mockMvc.perform(get("/api/v1/reports/daily?date=" + today)
                        .header("Authorization", "Bearer " + owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalInvoices", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.returnsCount", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.refundsTotal", greaterThanOrEqualTo(2000.0)));

        mockMvc.perform(get("/api/v1/reports/weekly")
                        .header("Authorization", "Bearer " + owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dailySeries.length()", is(7)));

        mockMvc.perform(get("/api/v1/reports/monthly?year=" + today.getYear() + "&month=" + today.getMonthValue())
                        .header("Authorization", "Bearer " + owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTransactions", greaterThanOrEqualTo(1)));

        mockMvc.perform(get("/api/v1/reports/yearly?year=" + today.getYear())
                        .header("Authorization", "Bearer " + owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.monthlyTrends.length()", is(12)));

        mockMvc.perform(get("/api/v1/reports/breakdown")
                        .header("Authorization", "Bearer " + owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inventoryValuation.totalUnitsInStock", greaterThanOrEqualTo(9)));

        mockMvc.perform(get("/api/v1/reports/export?type=DAILY&format=CSV")
                        .header("Authorization", "Bearer " + owner))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/reports/export?type=DAILY&format=PDF")
                        .header("Authorization", "Bearer " + owner))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));
    }
}
