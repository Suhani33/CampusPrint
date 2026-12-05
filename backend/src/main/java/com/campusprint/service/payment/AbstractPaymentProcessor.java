package com.campusprint.service.payment;

import com.campusprint.dto.PaymentVerifyResult;
import com.campusprint.exception.PaymentException;
import com.campusprint.model.entity.Payment;
import com.campusprint.model.entity.PrintOrder;
import com.campusprint.model.enums.PaymentStatus;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Abstract base class sharing transaction reference generation and amount verification.
 */
public abstract class AbstractPaymentProcessor implements PaymentProcessor {

    protected String generateTransactionRef(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();
    }

    protected void validateExactAmount(PrintOrder order, BigDecimal amount) {
        if (amount == null || order.getTotalAmount().compareTo(amount) != 0) {
            throw new PaymentException("Payment amount mismatch for order " + order.getOrderCode());
        }
    }

    @Override
    public PaymentVerifyResult refundPayment(Payment payment) {
        if (payment.getStatus() != PaymentStatus.PAID) {
            throw new PaymentException("Only paid transactions can be refunded.");
        }
        return new PaymentVerifyResult(
                PaymentStatus.REFUNDED,
                "RFND-" + payment.getTransactionRef(),
                "Refund processed for transaction " + payment.getTransactionRef()
        );
    }
}
