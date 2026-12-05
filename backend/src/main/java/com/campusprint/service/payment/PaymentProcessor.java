package com.campusprint.service.payment;

import com.campusprint.dto.PaymentInitResult;
import com.campusprint.dto.PaymentVerifyResult;
import com.campusprint.model.entity.Payment;
import com.campusprint.model.entity.PrintOrder;
import com.campusprint.model.enums.PaymentMethod;

import java.math.BigDecimal;

/**
 * Abstraction for payment gateway integrations (UPI, QR Code, Sandbox Gateway).
 */
public interface PaymentProcessor {

    boolean supports(PaymentMethod method);

    PaymentInitResult initiatePayment(PrintOrder order, BigDecimal amount);

    PaymentVerifyResult verifyPayment(Payment payment, String gatewayConfirmationCode, boolean simulateFailure);

    PaymentVerifyResult refundPayment(Payment payment);
}
