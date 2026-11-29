package com.payment.payments.acquirer.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Pattern;


import java.util.UUID;

public record AuthorizeRequest(
        @NotNull UUID transactionId,
        @NotBlank @Pattern(regexp = "\\d{13,19}") String pan,
        @Min(1) @Max(12) int expMonth,
        @Min(2000) int expYear,
        @NotBlank @Pattern(regexp = "\\d{3,4}") String cvv,
        @Positive long amount
) {
    @Override
    public String toString() {
        return "AuthorizeRequest[transactionId=" + transactionId + ", amount=" + amount + "]";
    }
}
