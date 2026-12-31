package com.ethnicretail;

import com.ethnicretail.barcode.Barcode;
import com.ethnicretail.barcode.Barcode.BarcodeType;
import com.ethnicretail.barcode.BarcodeDtos.CreateBarcodeRequest;
import com.ethnicretail.barcode.BarcodeRepository;
import com.ethnicretail.product.CategoryRepository;
import com.ethnicretail.product.ProductDtos.CreateProductRequest;
import com.ethnicretail.product.ProductDtos.CreateVariantRequest;
import com.ethnicretail.product.ProductDtos.StatusToggleRequest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class BarcodeIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private BarcodeRepository barcodeRepository;

    private UUID createSampleProductAndVariant(String sku, String barcode, BarcodeType type) throws Exception {
        UUID catId = categoryRepository.findByStoreIdOrderByDisplayOrderAscNameAsc(defaultStoreId).get(0).getId();
        var req = new CreateProductRequest(
                catId, "Kanjeevaram Zari Saree", "Nalli", "Pure silk", "Silk", "5007", null, true,
                List.of(new CreateVariantRequest(sku, "Maroon", "Free", "KNJ-1",
                        new BigDecimal("2000.00"), new BigDecimal("3500.00"), new BigDecimal("5.00"),
                        false, 10, 3, barcode, type))
        );
        var res = mockMvc.perform(post("/api/v1/products")
                        .header("Authorization", "Bearer " + ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        return UUID.fromString(root.get("variants").get(0).get("id").asText());
    }

    @Test
    void validBarcodeScanPreservesLeadingZeros() throws Exception {
        String codeWithLeadingZeros = "0012345678905";
        createSampleProductAndVariant("SKU-LZ-1", codeWithLeadingZeros, BarcodeType.EAN_13);

        mockMvc.perform(get("/api/v1/barcodes/" + codeWithLeadingZeros)
                        .header("Authorization", "Bearer " + cashierToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.barcodeValue", is(codeWithLeadingZeros)))
                .andExpect(jsonPath("$.sku", is("SKU-LZ-1")))
                .andExpect(jsonPath("$.sellingPrice", is(3500.00)))
                .andExpect(jsonPath("$.quantityOnHand", is(10)));
    }

    @Test
    void unknownBarcodeReturns404() throws Exception {
        mockMvc.perform(get("/api/v1/barcodes/9999999999999")
                        .header("Authorization", "Bearer " + cashierToken()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code", is("BARCODE_NOT_FOUND")));
    }

    @Test
    void duplicateBarcodeRejectedWith409() throws Exception {
        UUID v1 = createSampleProductAndVariant("SKU-DUP-1", "8901112223334", BarcodeType.EAN_13);
        UUID v2 = createSampleProductAndVariant("SKU-DUP-2", "8901112223335", BarcodeType.EAN_13);

        var dupReq = new CreateBarcodeRequest(v2, "8901112223334", BarcodeType.EAN_13, false);
        mockMvc.perform(post("/api/v1/barcodes")
                        .header("Authorization", "Bearer " + ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dupReq)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", is("DUPLICATE_BARCODE")));
    }

    @Test
    void ambiguousCaseConflictDetected() throws Exception {
        UUID v1 = createSampleProductAndVariant("SKU-AMB-1", "AMB-CODE-101", BarcodeType.CODE_128);
        UUID v2 = createSampleProductAndVariant("SKU-AMB-2", "AMB-CODE-999", BarcodeType.CODE_128);

        Barcode b2 = new Barcode();
        b2.setId(UUID.randomUUID());
        b2.setStoreId(defaultStoreId);
        b2.setVariantId(v2);
        b2.setBarcodeValue("amb-code-101");
        b2.setBarcodeType(BarcodeType.CODE_128);
        b2.setPrimary(false);
        b2.setActive(true);
        b2.setCreatedAt(OffsetDateTime.now());
        barcodeRepository.save(b2);

        mockMvc.perform(get("/api/v1/barcodes/Amb-Code-101")
                        .header("Authorization", "Bearer " + cashierToken()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", is("AMBIGUOUS_BARCODE")));
    }

    @Test
    void inactiveProductOrVariantReturns409OnScan() throws Exception {
        UUID catId = categoryRepository.findByStoreIdOrderByDisplayOrderAscNameAsc(defaultStoreId).get(0).getId();
        var req = new CreateProductRequest(
                catId, "Inactive Bridal Lehenga", "Raj", "Desc", "Velvet", "6204", null, true,
                List.of(new CreateVariantRequest("SKU-INACT-1", "Red", "M", "D1",
                        new BigDecimal("5000.00"), new BigDecimal("8500.00"), new BigDecimal("12.00"),
                        false, 3, 2, "12345678", BarcodeType.EAN_8))
        );
        var res = mockMvc.perform(post("/api/v1/products")
                        .header("Authorization", "Bearer " + ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();
        String productId = objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(patch("/api/v1/products/" + productId + "/status")
                        .header("Authorization", "Bearer " + ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new StatusToggleRequest(false))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/barcodes/12345678")
                        .header("Authorization", "Bearer " + cashierToken()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", is("INACTIVE_PRODUCT")));
    }

    @Test
    void mappingBarcodeWithCustomSellingPriceUpdatesVariantPrice() throws Exception {
        UUID v1 = createSampleProductAndVariant("SKU-PRC-1", "8909998887771", BarcodeType.EAN_13);

        var req = new CreateBarcodeRequest(v1, "8909998887772", BarcodeType.EAN_13, false, new BigDecimal("2899.00"));
        mockMvc.perform(post("/api/v1/barcodes")
                        .header("Authorization", "Bearer " + ownerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/barcodes/8909998887772")
                        .header("Authorization", "Bearer " + cashierToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sellingPrice", is(2899.00)));
    }
}
