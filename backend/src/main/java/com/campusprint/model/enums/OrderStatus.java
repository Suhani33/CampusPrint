package com.campusprint.model.enums;

/**
 * Full order lifecycle statuses for CampusPrint.
 */
public enum OrderStatus {
    ORDER_PLACED("Order Placed", "badge-secondary"),
    PAYMENT_PENDING_VERIFICATION("Payment Verification Pending", "badge-warning"),
    PAYMENT_CONFIRMED("Payment Confirmed", "badge-info"),
    PAYMENT_FAILED("Payment Failed", "badge-danger"),
    ORDER_ACCEPTED("Order Accepted", "badge-primary"),
    WAITING_IN_QUEUE("Waiting in Print Queue", "badge-warning"),
    PRINTING_IN_PROGRESS("Printing in Progress", "badge-primary"),
    PRINTING_COMPLETED("Printing Completed", "badge-info"),
    READY_FOR_COLLECTION("Ready for Collection", "badge-success"),
    COLLECTED("Collected", "badge-dark"),
    ORDER_REJECTED("Order Rejected", "badge-danger"),
    ORDER_CANCELLED("Order Cancelled", "badge-secondary"),
    REFUND_INITIATED("Refund Initiated", "badge-warning"),
    REFUNDED("Refunded", "badge-secondary");

    private final String displayName;
    private final String badgeClass;

    OrderStatus(String displayName, String badgeClass) {
        this.displayName = displayName;
        this.badgeClass = badgeClass;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getBadgeClass() {
        return badgeClass;
    }

    public boolean isQueueEligible() {
        return this == PAYMENT_CONFIRMED
                || this == ORDER_ACCEPTED
                || this == WAITING_IN_QUEUE;
    }

    public boolean isTerminal() {
        return this == COLLECTED
                || this == ORDER_REJECTED
                || this == ORDER_CANCELLED
                || this == REFUNDED;
    }
}
