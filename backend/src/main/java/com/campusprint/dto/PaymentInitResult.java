package com.campusprint.dto;

import com.campusprint.model.enums.PaymentMethod;

import java.math.BigDecimal;

public record PaymentInitResult(
        String transactionRef,
        PaymentMethod method,
        BigDecimal amount,
        String upiId,
        String merchantName,
        String upiUri,
        String qrCodeBase64,
        boolean customQrUsed,
        boolean sandboxMode,
        String gatewayOrderToken
) {
}
