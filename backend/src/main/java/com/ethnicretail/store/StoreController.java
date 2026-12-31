package com.ethnicretail.store;

import com.ethnicretail.store.StoreDtos.StoreSettingsDto;
import com.ethnicretail.store.StoreDtos.TaxConfigurationDto;
import com.ethnicretail.store.StoreDtos.TaxConfigurationRequest;
import com.ethnicretail.store.StoreDtos.UpdateStoreSettingsRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class StoreController {

    private final StoreService storeService;

    public StoreController(StoreService storeService) {
        this.storeService = storeService;
    }

    @GetMapping("/store/settings")
    public StoreSettingsDto getSettings() {
        return storeService.getCurrentSettings();
    }

    @PutMapping("/store/settings")
    @PreAuthorize("hasRole('OWNER')")
    public StoreSettingsDto updateSettings(@Valid @RequestBody UpdateStoreSettingsRequest request) {
        return storeService.updateCurrentSettings(request);
    }

    @GetMapping("/tax-configurations")
    public List<TaxConfigurationDto> listTaxConfigurations() {
        return storeService.listTaxConfigurations();
    }

    @PostMapping("/tax-configurations")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('OWNER')")
    public TaxConfigurationDto createTaxConfiguration(@Valid @RequestBody TaxConfigurationRequest request) {
        return storeService.createTaxConfiguration(request);
    }

    @PutMapping("/tax-configurations/{id}")
    @PreAuthorize("hasRole('OWNER')")
    public TaxConfigurationDto updateTaxConfiguration(@PathVariable UUID id,
                                                      @Valid @RequestBody TaxConfigurationRequest request) {
        return storeService.updateTaxConfiguration(id, request);
    }
}
