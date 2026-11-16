package com.payment.payments.gateway.dto;

import java.util.UUID;

public record PaymentResponse(
        UUID paymentId,
        String orderId,
        long amount,
        String status,
        String payUrl
) {
}
