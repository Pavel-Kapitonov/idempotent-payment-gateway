package com.payment.payments.gateway.controller;

import com.payment.payments.gateway.dto.CreatePaymentRequest;
import com.payment.payments.gateway.dto.PaymentResponse;
import com.payment.payments.gateway.entity.Payment;
import com.payment.payments.gateway.service.PaymentService;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.ResponseStatus;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {
    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentResponse create(@RequestHeader("X-Api-Key") String apiKey,
                                  @Valid @RequestBody CreatePaymentRequest request) {
        Payment payment = paymentService.createPayment(apiKey, request);
        return new PaymentResponse(
                payment.getPaymentId(),
                payment.getMerchantOrderId(),
                payment.getAmount(),
                payment.getStatus().name(),
                "/pay/" + payment.getPaymentId()
        );
    }
}
