package com.campusprint.service.payment;

import com.campusprint.dto.PaymentInitResult;
import com.campusprint.dto.PaymentVerifyResult;
import com.campusprint.model.entity.Payment;
import com.campusprint.model.entity.PrintOrder;
import com.campusprint.model.entity.PrintShop;
import com.campusprint.model.enums.PaymentMethod;
import com.campusprint.model.enums.PaymentStatus;
import com.campusprint.service.PaymentSettingsService;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class SandboxGatewayPaymentProcessor extends AbstractPaymentProcessor {

    private final PaymentSettingsService paymentSettingsService;

    public SandboxGatewayPaymentProcessor(PaymentSettingsService paymentSettingsService) {
        this.paymentSettingsService = paymentSettingsService;
    }

    @Override
    public boolean supports(PaymentMethod method) {
        return method == PaymentMethod.SANDBOX_GATEWAY;
    }

    @Override
    public PaymentInitResult initiatePayment(PrintOrder order, BigDecimal amount) {
        validateExactAmount(order, amount);
        PrintShop shop = paymentSettingsService.getActiveShop();
        if (!shop.isSandboxMode()) {
            throw new com.campusprint.exception.PaymentException(
                    "Sandbox Payment Gateway is disabled in Live UPI mode. Please pay using UPI QR Code or UPI ID.");
        }
        String txnRef = generateTransactionRef("SBX");
        String token = "GW-" + order.getOrderCode();
        return new PaymentInitResult(
                txnRef,
                PaymentMethod.SANDBOX_GATEWAY,
                amount,
                paymentSettingsService.resolveUpiId(shop),
                paymentSettingsService.resolveMerchantName(shop),
                null,
                null,
                false,
                shop.isSandboxMode(),
                token
        );
    }

    @Override
    public PaymentVerifyResult verifyPayment(Payment payment, String gatewayConfirmationCode, boolean simulateFailure) {
        if (simulateFailure) {
            return new PaymentVerifyResult(PaymentStatus.FAILED, null, "Sandbox gateway simulated failure.");
        }
        String ref = (gatewayConfirmationCode != null && !gatewayConfirmationCode.isBlank())
                ? gatewayConfirmationCode.trim().toUpperCase()
                : "SBX-AUTH-" + System.currentTimeMillis();
        return new PaymentVerifyResult(
                PaymentStatus.PAID,
                ref,
                "Sandbox gateway authorized transaction."
        );
    }
}
