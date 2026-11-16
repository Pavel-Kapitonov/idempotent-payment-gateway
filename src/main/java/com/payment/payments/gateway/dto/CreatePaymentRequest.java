package com.payment.payments.gateway.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

public record CreatePaymentRequest(
    @NotBlank String orderId,
    @Positive long amount,
    @NotBlank String returnUrl
) {
}
