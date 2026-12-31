package com.ethnicretail.store;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "store_settings")
public class StoreSettings {

    public enum PricingMode {
        INCLUSIVE,
        EXCLUSIVE
    }

    @Id
    private UUID id;

    @Column(name = "store_id", nullable = false, unique = true)
    private UUID storeId;

    @Column(name = "shop_name", nullable = false, length = 200)
    private String shopName;

    @Column(length = 255)
    private String tagline;

    @Column(columnDefinition = "TEXT")
    private String address;

    @Column(length = 30)
    private String phone;

    @Column(length = 150)
    private String email;

    @Column(name = "gst_enabled", nullable = false)
    private boolean gstEnabled = false;

    @Column(length = 20)
    private String gstin;

    @Column(name = "state_code", length = 10)
    private String stateCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "default_pricing_mode", nullable = false, length = 20)
    private PricingMode defaultPricingMode = PricingMode.INCLUSIVE;

    @Column(name = "allow_anonymous_billing", nullable = false)
    private boolean allowAnonymousBilling = true;

    @Column(name = "credit_payment_enabled", nullable = false)
    private boolean creditPaymentEnabled = false;

    @Column(name = "invoice_prefix", nullable = false, length = 20)
    private String invoicePrefix = "ETH";

    @Column(name = "next_invoice_seq", nullable = false)
    private long nextInvoiceSeq = 1L;

    @Column(name = "return_policy", columnDefinition = "TEXT")
    private String returnPolicy;

    @Column(name = "terms_and_conditions", columnDefinition = "TEXT")
    private String termsAndConditions;

    @Column(name = "receipt_footer_message", columnDefinition = "TEXT")
    private String receiptFooterMessage;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getStoreId() { return storeId; }
    public void setStoreId(UUID storeId) { this.storeId = storeId; }
    public String getShopName() { return shopName; }
    public void setShopName(String shopName) { this.shopName = shopName; }
    public String getTagline() { return tagline; }
    public void setTagline(String tagline) { this.tagline = tagline; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public boolean isGstEnabled() { return gstEnabled; }
    public void setGstEnabled(boolean gstEnabled) { this.gstEnabled = gstEnabled; }
    public String getGstin() { return gstin; }
    public void setGstin(String gstin) { this.gstin = gstin; }
    public String getStateCode() { return stateCode; }
    public void setStateCode(String stateCode) { this.stateCode = stateCode; }
    public PricingMode getDefaultPricingMode() { return defaultPricingMode; }
    public void setDefaultPricingMode(PricingMode defaultPricingMode) { this.defaultPricingMode = defaultPricingMode; }
    public boolean isAllowAnonymousBilling() { return allowAnonymousBilling; }
    public void setAllowAnonymousBilling(boolean allowAnonymousBilling) { this.allowAnonymousBilling = allowAnonymousBilling; }
    public boolean isCreditPaymentEnabled() { return creditPaymentEnabled; }
    public void setCreditPaymentEnabled(boolean creditPaymentEnabled) { this.creditPaymentEnabled = creditPaymentEnabled; }
    public String getInvoicePrefix() { return invoicePrefix; }
    public void setInvoicePrefix(String invoicePrefix) { this.invoicePrefix = invoicePrefix; }
    public long getNextInvoiceSeq() { return nextInvoiceSeq; }
    public void setNextInvoiceSeq(long nextInvoiceSeq) { this.nextInvoiceSeq = nextInvoiceSeq; }
    public String getReturnPolicy() { return returnPolicy; }
    public void setReturnPolicy(String returnPolicy) { this.returnPolicy = returnPolicy; }
    public String getTermsAndConditions() { return termsAndConditions; }
    public void setTermsAndConditions(String termsAndConditions) { this.termsAndConditions = termsAndConditions; }
    public String getReceiptFooterMessage() { return receiptFooterMessage; }
    public void setReceiptFooterMessage(String receiptFooterMessage) { this.receiptFooterMessage = receiptFooterMessage; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
