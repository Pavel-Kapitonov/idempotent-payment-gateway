package com.payment.payments.gateway.dto;

import com.payment.payments.gateway.entity.Payment;

import java.util.UUID;

public record PaymentResponse(
        UUID paymentId,
        String orderId,
        long amount,
        String status,
        String payUrl
) {
    public static PaymentResponse from(Payment payment) {
        return new PaymentResponse(
                payment.getPaymentId(),
                payment.getMerchantOrderId(),
                payment.getAmount(),
                payment.getStatus().name(),
                "/pay/" + payment.getPaymentId()
        );
    }
}
