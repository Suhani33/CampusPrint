package com.campusprint.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * Represents a campus print shop location (supports multi-shop expansion).
 */
@Entity
@Table(name = "print_shops")
public class PrintShop extends BaseEntity {

    @Column(name = "shop_code", nullable = false, unique = true, length = 32)
    private String shopCode;

    @Column(name = "shop_name", nullable = false, length = 120)
    private String shopName;

    @Column(name = "location", nullable = false, length = 200)
    private String location;

    @Column(name = "contact_email", nullable = false, length = 150)
    private String contactEmail;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Column(name = "upi_id", length = 120)
    private String upiId = "suhanigouda33@oksbi";

    @Column(name = "merchant_name", length = 120)
    private String merchantName = "suhani Gouda";

    @Column(name = "upi_aid", length = 120)
    private String upiAid;

    @Column(name = "custom_qr_filename", length = 255)
    private String customQrFilename;

    @Column(name = "use_custom_qr")
    private Boolean useCustomQr = false;

    @Column(name = "sandbox_mode")
    private Boolean sandboxMode = false;

    @Column(name = "payment_flow_version")
    private Integer paymentFlowVersion = 2;

    public PrintShop() {
    }

    public PrintShop(String shopCode, String shopName, String location, String contactEmail) {
        this.shopCode = shopCode;
        this.shopName = shopName;
        this.location = location;
        this.contactEmail = contactEmail;
        this.active = true;
    }

    public String getShopCode() {
        return shopCode;
    }

    public void setShopCode(String shopCode) {
        this.shopCode = shopCode;
    }

    public String getShopName() {
        return shopName;
    }

    public void setShopName(String shopName) {
        this.shopName = shopName;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getContactEmail() {
        return contactEmail;
    }

    public void setContactEmail(String contactEmail) {
        this.contactEmail = contactEmail;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public String getUpiId() {
        return upiId;
    }

    public void setUpiId(String upiId) {
        this.upiId = upiId;
    }

    public String getMerchantName() {
        return merchantName;
    }

    public void setMerchantName(String merchantName) {
        this.merchantName = merchantName;
    }

    public String getUpiAid() {
        return upiAid;
    }

    public void setUpiAid(String upiAid) {
        this.upiAid = upiAid;
    }

    public String getCustomQrFilename() {
        return customQrFilename;
    }

    public void setCustomQrFilename(String customQrFilename) {
        this.customQrFilename = customQrFilename;
    }

    public boolean isUseCustomQr() {
        return Boolean.TRUE.equals(useCustomQr);
    }

    public void setUseCustomQr(boolean useCustomQr) {
        this.useCustomQr = useCustomQr;
    }

    public boolean isSandboxMode() {
        return Boolean.TRUE.equals(sandboxMode);
    }

    public void setSandboxMode(boolean sandboxMode) {
        this.sandboxMode = sandboxMode;
    }

    public Integer getPaymentFlowVersion() {
        return paymentFlowVersion;
    }

    public void setPaymentFlowVersion(Integer paymentFlowVersion) {
        this.paymentFlowVersion = paymentFlowVersion;
    }
}
