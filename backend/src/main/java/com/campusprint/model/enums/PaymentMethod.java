package com.campusprint.model.enums;

public enum PaymentMethod {
    UPI("UPI ID Payment"),
    QR_CODE("UPI QR Code"),
    SANDBOX_GATEWAY("Sandbox Payment Gateway");

    private final String displayName;

    PaymentMethod(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
