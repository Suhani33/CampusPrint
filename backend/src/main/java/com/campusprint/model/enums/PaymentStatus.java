package com.campusprint.model.enums;

public enum PaymentStatus {
    PENDING("Pending"),
    VERIFICATION_PENDING("Verification Pending"),
    PAID("Paid"),
    FAILED("Failed"),
    REFUND_INITIATED("Refund Initiated"),
    REFUNDED("Refunded");

    private final String displayName;

    PaymentStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
