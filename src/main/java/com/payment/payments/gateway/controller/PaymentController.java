package com.payment.payments.gateway.controller;

import com.payment.payments.gateway.dto.CreatePaymentRequest;
import com.payment.payments.gateway.dto.CreatePaymentResult;
import com.payment.payments.gateway.dto.PaymentResponse;
import com.payment.payments.gateway.entity.Payment;
import com.payment.payments.gateway.service.PaymentService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {
    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping
    public ResponseEntity<PaymentResponse> create(@RequestHeader("X-Api-Key") String apiKey,
                                  @RequestHeader("Idempotency-Key") String idempotencyKey,
                                  @Valid @RequestBody CreatePaymentRequest request) {

        CreatePaymentResult result = paymentService.createPayment(apiKey, idempotencyKey, request);

        ResponseEntity.BodyBuilder response = ResponseEntity.status(result.httpStatus());
        if (result.replayed()) {
            response.header("Idempotend-Replayed", "true");
        }
        return response.body(result.body());
    }

    @GetMapping("/{id}")
    public PaymentResponse get(
            @RequestHeader("X-Api-Key") String apiKey,
            @PathVariable UUID id) {

        return paymentService.getPayment(apiKey, id);
    }
}
