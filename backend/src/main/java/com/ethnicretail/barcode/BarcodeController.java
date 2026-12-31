package com.ethnicretail.barcode;

import com.ethnicretail.barcode.BarcodeDtos.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/barcodes")
public class BarcodeController {

    private final BarcodeService barcodeService;

    public BarcodeController(BarcodeService barcodeService) {
        this.barcodeService = barcodeService;
    }

    @GetMapping("/{code}")
    public BarcodeScanResult scan(@PathVariable String code) {
        return barcodeService.scanBarcode(code);
    }

    @GetMapping("/variant/{variantId}")
    public List<BarcodeDto> listByVariant(@PathVariable UUID variantId) {
        return barcodeService.listByVariant(variantId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
    public BarcodeDto create(@Valid @RequestBody CreateBarcodeRequest request) {
        return barcodeService.createBarcode(request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
    public void delete(@PathVariable UUID id) {
        barcodeService.deleteBarcode(id);
    }
}
