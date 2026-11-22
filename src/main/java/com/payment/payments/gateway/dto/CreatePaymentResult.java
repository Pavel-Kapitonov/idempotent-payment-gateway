package com.payment.payments.gateway.dto;

public record CreatePaymentResult(int httpStatus, PaymentResponse body, boolean replayed) {
}
