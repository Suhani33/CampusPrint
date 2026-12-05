package com.campusprint.dto;

import com.campusprint.model.enums.OrderStatus;
import com.campusprint.model.enums.PaymentStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record QueuedOrderDto(
        int queuePosition,
        Long orderId,
        String orderCode,
        String studentName,
        String usn,
        String department,
        int totalPages,
        BigDecimal totalAmount,
        OrderStatus status,
        PaymentStatus paymentStatus,
        LocalDateTime submittedAt
) {
}
