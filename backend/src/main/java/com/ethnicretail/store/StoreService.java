package com.ethnicretail.store;

import com.ethnicretail.audit.AuditService;
import com.ethnicretail.common.ApiException;
import com.ethnicretail.security.SecurityUtils;
import com.ethnicretail.store.StoreDtos.StoreSettingsDto;
import com.ethnicretail.store.StoreDtos.TaxConfigurationDto;
import com.ethnicretail.store.StoreDtos.TaxConfigurationRequest;
import com.ethnicretail.store.StoreDtos.UpdateStoreSettingsRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class StoreService {

    private final StoreSettingsRepository settingsRepository;
    private final TaxConfigurationRepository taxConfigurationRepository;
    private final AuditService auditService;
    private final ConcurrentHashMap<UUID, Object> invoiceLocks = new ConcurrentHashMap<>();

    public StoreService(StoreSettingsRepository settingsRepository,
                        TaxConfigurationRepository taxConfigurationRepository,
                        AuditService auditService) {
        this.settingsRepository = settingsRepository;
        this.taxConfigurationRepository = taxConfigurationRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public StoreSettings getSettingsEntity(UUID storeId) {
        return settingsRepository.findByStoreId(storeId)
                .orElseThrow(() -> ApiException.notFound("Store settings not configured for store " + storeId));
    }

    @Transactional(readOnly = true)
    public StoreSettingsDto getCurrentSettings() {
        return StoreSettingsDto.from(getSettingsEntity(SecurityUtils.currentStoreId()));
    }

    @Transactional
    public StoreSettingsDto updateCurrentSettings(UpdateStoreSettingsRequest request) {
        UUID storeId = SecurityUtils.currentStoreId();
        StoreSettings settings = settingsRepository.findByStoreId(storeId)
                .orElseThrow(() -> ApiException.notFound("Store settings not found"));

        StoreSettingsDto oldSnapshot = StoreSettingsDto.from(settings);

        if (request.gstEnabled() && (request.gstin() == null || request.gstin().isBlank())) {
            throw ApiException.badRequest("GSTIN is required when GST is enabled.");
        }

        settings.setShopName(request.shopName().trim());
        settings.setTagline(request.tagline());
        settings.setAddress(request.address());
        settings.setPhone(request.phone());
        settings.setEmail(request.email());
        settings.setGstEnabled(request.gstEnabled());
        settings.setGstin(request.gstin() != null ? request.gstin().trim().toUpperCase() : null);
        settings.setStateCode(request.stateCode());
        settings.setDefaultPricingMode(request.defaultPricingMode());
        settings.setAllowAnonymousBilling(request.allowAnonymousBilling());
        settings.setCreditPaymentEnabled(request.creditPaymentEnabled());
        settings.setInvoicePrefix(request.invoicePrefix().trim().toUpperCase());
        settings.setReturnPolicy(request.returnPolicy());
        settings.setTermsAndConditions(request.termsAndConditions());
        settings.setReceiptFooterMessage(request.receiptFooterMessage());
        settings.setUpdatedAt(OffsetDateTime.now());

        StoreSettings saved = settingsRepository.save(settings);
        StoreSettingsDto newSnapshot = StoreSettingsDto.from(saved);
        auditService.log("STORE_SETTINGS_UPDATED", "STORE_SETTINGS", saved.getId().toString(), oldSnapshot, newSnapshot);
        return newSnapshot;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public String allocateNextInvoiceNumber(UUID storeId) {
        Object lock = invoiceLocks.computeIfAbsent(storeId, k -> new Object());
        synchronized (lock) {
            StoreSettings settings = settingsRepository.findByStoreIdForUpdate(storeId)
                    .orElseThrow(() -> ApiException.notFound("Store settings not found"));
            long seq = settings.getNextInvoiceSeq();
            settings.setNextInvoiceSeq(seq + 1);
            settings.setUpdatedAt(OffsetDateTime.now());
            settingsRepository.saveAndFlush(settings);
            return String.format("%s-%06d", settings.getInvoicePrefix(), seq);
        }
    }

    @Transactional(readOnly = true)
    public List<TaxConfigurationDto> listTaxConfigurations() {
        UUID storeId = SecurityUtils.currentStoreId();
        return taxConfigurationRepository.findByStoreIdOrderByGstRateAsc(storeId)
                .stream()
                .map(TaxConfigurationDto::from)
                .toList();
    }

    @Transactional
    public TaxConfigurationDto createTaxConfiguration(TaxConfigurationRequest request) {
        UUID storeId = SecurityUtils.currentStoreId();
        OffsetDateTime now = OffsetDateTime.now();
        TaxConfiguration tax = new TaxConfiguration();
        tax.setId(UUID.randomUUID());
        tax.setStoreId(storeId);
        tax.setName(request.name().trim());
        tax.setHsnCode(request.hsnCode());
        tax.setGstRate(request.taxExempt() ? java.math.BigDecimal.ZERO : request.gstRate());
        tax.setTaxExempt(request.taxExempt());
        tax.setEffectiveFrom(request.effectiveFrom());
        tax.setActive(request.active());
        tax.setCreatedAt(now);
        tax.setUpdatedAt(now);

        TaxConfiguration saved = taxConfigurationRepository.save(tax);
        TaxConfigurationDto dto = TaxConfigurationDto.from(saved);
        auditService.log("TAX_CONFIG_CREATED", "TAX_CONFIGURATION", saved.getId().toString(), null, dto);
        return dto;
    }

    @Transactional
    public TaxConfigurationDto updateTaxConfiguration(UUID id, TaxConfigurationRequest request) {
        UUID storeId = SecurityUtils.currentStoreId();
        TaxConfiguration tax = taxConfigurationRepository.findById(id)
                .filter(t -> t.getStoreId().equals(storeId))
                .orElseThrow(() -> ApiException.notFound("Tax configuration not found"));

        TaxConfigurationDto oldDto = TaxConfigurationDto.from(tax);
        tax.setName(request.name().trim());
        tax.setHsnCode(request.hsnCode());
        tax.setGstRate(request.taxExempt() ? java.math.BigDecimal.ZERO : request.gstRate());
        tax.setTaxExempt(request.taxExempt());
        tax.setEffectiveFrom(request.effectiveFrom());
        tax.setActive(request.active());
        tax.setUpdatedAt(OffsetDateTime.now());

        TaxConfiguration saved = taxConfigurationRepository.save(tax);
        TaxConfigurationDto newDto = TaxConfigurationDto.from(saved);
        auditService.log("TAX_CONFIG_UPDATED", "TAX_CONFIGURATION", saved.getId().toString(), oldDto, newDto);
        return newDto;
    }
}
