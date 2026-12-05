package com.campusprint.service.payment;

import com.campusprint.dto.PaymentInitResult;
import com.campusprint.dto.PaymentVerifyResult;
import com.campusprint.exception.PaymentException;
import com.campusprint.model.entity.Payment;
import com.campusprint.model.entity.PrintOrder;
import com.campusprint.model.entity.PrintShop;
import com.campusprint.model.enums.PaymentMethod;
import com.campusprint.model.enums.PaymentStatus;
import com.campusprint.service.PaymentSettingsService;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.Base64;

@Component
public class QrPaymentProcessor extends UpiPaymentProcessor {

    public QrPaymentProcessor(PaymentSettingsService paymentSettingsService) {
        super(paymentSettingsService);
    }

    @Override
    public boolean supports(PaymentMethod method) {
        return method == PaymentMethod.QR_CODE;
    }

    @Override
    public PaymentInitResult initiatePayment(PrintOrder order, BigDecimal amount) {
        validateExactAmount(order, amount);
        PrintShop shop = paymentSettingsService.getActiveShop();
        String upiId = paymentSettingsService.resolveUpiId(shop);
        String merchantName = paymentSettingsService.resolveMerchantName(shop);
        String txnRef = generateTransactionRef("QR");
        String upiUri = buildUpiIntentUri(order, amount, upiId, merchantName, shop.getUpiAid());

        boolean usingCustomQr = false;
        String qrBase64 = null;
        if (shop.isUseCustomQr()) {
            qrBase64 = paymentSettingsService.loadCustomQrBase64(shop);
            usingCustomQr = (qrBase64 != null);
        }
        if (qrBase64 == null) {
            qrBase64 = generateQrPngBase64(upiUri);
        }

        return new PaymentInitResult(
                txnRef,
                PaymentMethod.QR_CODE,
                amount,
                upiId,
                merchantName,
                upiUri,
                qrBase64,
                usingCustomQr,
                shop.isSandboxMode(),
                txnRef
        );
    }

    @Override
    public PaymentVerifyResult verifyPayment(Payment payment, String gatewayConfirmationCode, boolean simulateFailure) {
        if (simulateFailure) {
            return new PaymentVerifyResult(PaymentStatus.FAILED, null, "QR scan payment timed out or failed.");
        }
        PrintShop shop = paymentSettingsService.getActiveShop();
        String ref = resolveUtrReference(shop, gatewayConfirmationCode, "QRUTR");
        if (!shop.isSandboxMode()) {
            return new PaymentVerifyResult(
                    PaymentStatus.VERIFICATION_PENDING,
                    ref,
                    "UTR " + ref + " submitted. Awaiting print shop verification."
            );
        }
        return new PaymentVerifyResult(PaymentStatus.PAID, ref, "QR payment verified successfully (Sandbox).");
    }

    private String generateQrPngBase64(String content) {
        try {
            QRCodeWriter writer = new QRCodeWriter();
            BitMatrix matrix = writer.encode(content, BarcodeFormat.QR_CODE, 230, 230);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (WriterException | IOException ex) {
            throw new PaymentException("Failed to generate UPI QR code.");
        }
    }
}
