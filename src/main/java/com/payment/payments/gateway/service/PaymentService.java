package com.payment.payments.gateway.service;

import com.payment.payments.gateway.dto.CreatePaymentRequest;
import com.payment.payments.gateway.repository.MerchantRepository;
import com.payment.payments.gateway.repository.PaymentRepository;
import com.payment.payments.gateway.util.HashUtil;

import com.payment.payments.gateway.entity.Payment;
import com.payment.payments.gateway.entity.Merchant;
import com.payment.payments.gateway.entity.PaymentStatus;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.http.HttpStatus;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.server.ResponseStatusException;


@Service
public class PaymentService {

    private final MerchantRepository merchantRepository;
    private final PaymentRepository paymentRepository;

    public PaymentService(MerchantRepository merchantRepository, PaymentRepository paymentRepository) {
        this.merchantRepository = merchantRepository;
        this.paymentRepository = paymentRepository;
    }

    @Transactional // на будущее (пока 1 запрос в бд)
    public Payment createPayment(String apiKey, CreatePaymentRequest request) {
        Merchant merchant = merchantRepository
                .findByApiHashKey(HashUtil.sha256Hex(apiKey))
                .filter(Merchant::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Invalid API Key"));

        Payment payment = new Payment();
        payment.setMerchantId(merchant.getId());
        payment.setMerchantOrderId(request.orderId());
        payment.setAmount(request.amount());
        payment.setCurrency("RUB");
        payment.setStatus(PaymentStatus.CREATED);
        payment.setReturnUrl(request.returnUrl());

        try {
            return paymentRepository.saveAndFlush(payment);
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Payment for this order already exists");
        }
    }
}
