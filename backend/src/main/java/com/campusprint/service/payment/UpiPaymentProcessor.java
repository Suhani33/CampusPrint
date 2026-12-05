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
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Component
public class UpiPaymentProcessor extends AbstractPaymentProcessor {

    protected final PaymentSettingsService paymentSettingsService;

    public UpiPaymentProcessor(PaymentSettingsService paymentSettingsService) {
        this.paymentSettingsService = paymentSettingsService;
    }

    @Override
    public boolean supports(PaymentMethod method) {
        return method == PaymentMethod.UPI;
    }

    @Override
    public PaymentInitResult initiatePayment(PrintOrder order, BigDecimal amount) {
        validateExactAmount(order, amount);
        PrintShop shop = paymentSettingsService.getActiveShop();
        String upiId = paymentSettingsService.resolveUpiId(shop);
        String merchantName = paymentSettingsService.resolveMerchantName(shop);
        String txnRef = generateTransactionRef("UPI");
        String upiUri = buildUpiIntentUri(order, amount, upiId, merchantName, shop.getUpiAid());
        return new PaymentInitResult(
                txnRef,
                PaymentMethod.UPI,
                amount,
                upiId,
                merchantName,
                upiUri,
                null,
                false,
                shop.isSandboxMode(),
                txnRef
        );
    }

    @Override
    public PaymentVerifyResult verifyPayment(Payment payment, String gatewayConfirmationCode, boolean simulateFailure) {
        if (simulateFailure) {
            return new PaymentVerifyResult(PaymentStatus.FAILED, null, "UPI payment declined by bank/user.");
        }
        PrintShop shop = paymentSettingsService.getActiveShop();
        String ref = resolveUtrReference(shop, gatewayConfirmationCode, "UTR");
        if (!shop.isSandboxMode()) {
            return new PaymentVerifyResult(
                    PaymentStatus.VERIFICATION_PENDING,
                    ref,
                    "UTR " + ref + " submitted. Awaiting print shop verification."
            );
        }
        return new PaymentVerifyResult(PaymentStatus.PAID, ref, "UPI payment verified successfully (Sandbox).");
    }

    protected String resolveUtrReference(PrintShop shop, String gatewayConfirmationCode, String fallbackPrefix) {
        String trimmed = gatewayConfirmationCode != null ? gatewayConfirmationCode.trim() : "";
        if (!shop.isSandboxMode()) {
            if (!trimmed.matches("[A-Za-z0-9]{10,35}") || trimmed.chars().distinct().count() <= 2) {
                throw new com.campusprint.exception.PaymentException(
                        "Enter your real 12-digit UPI UTR / Transaction Reference ID from GPay, PhonePe, or Paytm after completing payment.");
            }
            return trimmed.toUpperCase();
        }
        return !trimmed.isEmpty() ? trimmed.toUpperCase() : fallbackPrefix + System.currentTimeMillis();
    }

    protected String buildUpiIntentUri(PrintOrder order, BigDecimal amount, String upiId, String merchantName, String upiAid) {
        String pa = encodeUpiParam(upiId);
        String pn = encodeUpiParam(merchantName);
        String tn = encodeUpiParam("CampusPrint " + order.getOrderCode());
        StringBuilder uri = new StringBuilder("upi://pay?pa=").append(pa).append("&pn=").append(pn);
        if (upiAid != null && !upiAid.isBlank()) {
            uri.append("&aid=").append(encodeUpiParam(upiAid.trim()));
        }
        uri.append("&am=").append(amount.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString())
                .append("&cu=INR&tn=").append(tn);
        return uri.toString();
    }

    private String encodeUpiParam(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
