package com.campusprint.dto;

import com.campusprint.model.enums.PaymentStatus;

public record PaymentVerifyResult(
        PaymentStatus status,
        String gatewayReference,
        String message
) {
}
