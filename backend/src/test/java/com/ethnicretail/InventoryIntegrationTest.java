package com.ethnicretail;

import com.ethnicretail.barcode.Barcode.BarcodeType;
import com.ethnicretail.billing.BillingDtos.*;
import com.ethnicretail.inventory.InventoryDtos.StockAdjustmentRequest;
import com.ethnicretail.inventory.InventoryMovement.MovementType;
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
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class InventoryIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private CategoryRepository categoryRepository;

    private UUID createVariant(String sku, int stock) throws Exception {
        UUID catId = categoryRepository.findByStoreIdOrderByDisplayOrderAscNameAsc(defaultStoreId).get(0).getId();
        var req = new CreateProductRequest(
                catId, "Inventory Saree " + sku, "Brand", "Desc", "Cotton", "5208", null, true,
                List.of(new CreateVariantRequest(sku, "Teal", "Free", "D1",
                        new BigDecimal("400.00"), new BigDecimal("800.00"), new BigDecimal("5.00"),
                        false, stock, 3, null, BarcodeType.CODE_128))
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

    @Test
    void stockAdditionDamageAndResalableVsDamagedReturns() throws Exception {
        UUID v1 = createVariant("INV-TEST-1", 5);

        // Purchase stock-in +5 -> 10
        var purchaseReq = new StockAdjustmentRequest(v1, MovementType.PURCHASE, 5, null,
                "New Weaver Batch", "B-2026-01", "Varanasi Looms", new BigDecimal("400.00"));
        mockMvc.perform(post("/api/v1/inventory/adjustments")
                        .header("Authorization", "Bearer " + managerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(purchaseReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantityOnHand", is(10)));

        // Damage adjustment -1 -> 9 on hand, 1 damaged
        var dmgReq = new StockAdjustmentRequest(v1, MovementType.DAMAGE, 1, null,
                "Water stain in showroom", null, null, null);
        mockMvc.perform(post("/api/v1/inventory/adjustments")
                        .header("Authorization", "Bearer " + managerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dmgReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantityOnHand", is(9)))
                .andExpect(jsonPath("$.damagedQuantity", is(1)));

        // Sale of 3 units -> 6 on hand
        var saleReq = new CreateSaleRequest(
                "inv-sale-" + UUID.randomUUID(), null, false, null, null, null,
                List.of(new SaleItemRequest(v1, 3, BigDecimal.ZERO, null)),
                List.of(new PaymentInput(PaymentMethod.CASH, new BigDecimal("2400.00"), null, null, false, false))
        );
        var saleRes = mockMvc.perform(post("/api/v1/sales")
                        .header("Authorization", "Bearer " + cashierToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(saleReq)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode saleNode = objectMapper.readTree(saleRes.getResponse().getContentAsString());
        UUID saleId = UUID.fromString(saleNode.get("id").asText());
        UUID saleItemId = UUID.fromString(saleNode.get("items").get(0).get("id").asText());

        // Return 1 RESALABLE (+1 to onHand -> 7) and 1 DAMAGED (+1 to damaged, NOT to onHand!)
        var ret1 = new CreateReturnRequest(saleId, PaymentMethod.CASH, "Size mismatch",
                List.of(new ReturnItemRequest(saleItemId, 1, StockCondition.RESALABLE, true, "Tags intact")));
        mockMvc.perform(post("/api/v1/returns")
                        .header("Authorization", "Bearer " + managerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ret1)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalRefundAmount", is(800.00)));

        var ret2 = new CreateReturnRequest(saleId, PaymentMethod.CASH, "Torn border",
                List.of(new ReturnItemRequest(saleItemId, 1, StockCondition.DAMAGED, true, "Damaged fabric")));
        mockMvc.perform(post("/api/v1/returns")
                        .header("Authorization", "Bearer " + managerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ret2)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/inventory/" + v1)
                        .header("Authorization", "Bearer " + ownerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantityOnHand", is(7)))
                .andExpect(jsonPath("$.damagedQuantity", is(2)));
    }

    @Test
    void concurrentSalesPreventOverselling() throws Exception {
        UUID v1 = createVariant("CONC-V1", 2);
        String token = cashierToken();

        ExecutorService pool = Executors.newFixedThreadPool(5);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();

        for (int i = 0; i < 5; i++) {
            futures.add(pool.submit(() -> {
                startLatch.await();
                var req = new CreateSaleRequest(
                        "conc-" + UUID.randomUUID(), null, false, null, null, null,
                        List.of(new SaleItemRequest(v1, 1, BigDecimal.ZERO, null)),
                        List.of(new PaymentInput(PaymentMethod.CASH, new BigDecimal("800.00"), null, null, false, false))
                );
                return mockMvc.perform(post("/api/v1/sales")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(req)))
                        .andReturn().getResponse().getStatus();
            }));
        }

        startLatch.countDown();
        int created = 0;
        for (Future<Integer> f : futures) {
            if (f.get(15, TimeUnit.SECONDS) == 201) {
                created++;
            }
        }
        pool.shutdown();

        assertEquals(2, created, "Exactly 2 concurrent sales should succeed for 2 units of stock");

        mockMvc.perform(get("/api/v1/inventory/" + v1)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantityOnHand", is(0)));
    }
}
