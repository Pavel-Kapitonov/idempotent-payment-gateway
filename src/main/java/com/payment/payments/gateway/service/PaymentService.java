package com.payment.payments.gateway.service;

import com.payment.payments.gateway.dto.CreatePaymentRequest;
import com.payment.payments.gateway.dto.CreatePaymentResult;
import com.payment.payments.gateway.dto.PaymentResponse;
import com.payment.payments.gateway.entity.PaymentEvent;
import com.payment.payments.gateway.repository.IdempotencyStore;
import com.payment.payments.gateway.repository.MerchantRepository;
import com.payment.payments.gateway.repository.PaymentEventRepository;
import com.payment.payments.gateway.repository.PaymentRepository;
import com.payment.payments.gateway.util.HashUtil;

import com.payment.payments.gateway.entity.Payment;
import com.payment.payments.gateway.entity.Merchant;
import com.payment.payments.gateway.entity.PaymentStatus;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.http.HttpStatus;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import java.util.Optional;
import java.util.UUID;


@Service
public class PaymentService {

    private static final int MAX_IDEM_KEY_LENGTH = 255;

    private IdempotencyStore idempotencyStore;
    private final MerchantRepository merchantRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentEventRepository eventRepository;
    private final JsonMapper jsonMapper;

    public PaymentService(MerchantRepository merchantRepository,
                          PaymentRepository paymentRepository,
                          PaymentEventRepository eventRepository,
                          IdempotencyStore idempotencyStore,
                          JsonMapper jsonMapper) {
        this.merchantRepository = merchantRepository;
        this.paymentRepository = paymentRepository;
        this.eventRepository = eventRepository;
        this.idempotencyStore = idempotencyStore;
        this.jsonMapper = jsonMapper;
    }

    @Transactional
    public CreatePaymentResult createPayment(String apiKey, String idemKey,
                                             CreatePaymentRequest request) {
        Merchant merchant = authenticate(apiKey);

        if (idemKey.isBlank() || idemKey.length() > MAX_IDEM_KEY_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid idemKey");
        }

        String requestHash = HashUtil.sha256Hex(jsonMapper.writeValueAsString(request));

        Optional<Long> claimId = idempotencyStore.claim(merchant.getId(), idemKey, requestHash);
        if (claimId.isEmpty()) {
            return replay(merchant.getId(), idemKey, requestHash);
        }

        Payment payment = insertPayment(merchant, request);
        eventRepository.save(new PaymentEvent(payment.getPaymentId(), null,
                PaymentStatus.CREATED, "PAYMENT_CREATED"));

        PaymentResponse response = PaymentResponse.from(payment);
        int status = HttpStatus.CREATED.value();
        idempotencyStore.complete(claimId.get(), payment.getPaymentId(), status,
                jsonMapper.writeValueAsString(response));

        return new CreatePaymentResult(status, response, false);
    }

    private Merchant authenticate(String apiKey) {
        return merchantRepository
                .findByApiHashKey(HashUtil.sha256Hex(apiKey))
                .filter(Merchant::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Invalid API Key"));
    }

    private Payment insertPayment(Merchant merchant, CreatePaymentRequest request) {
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
            if (isOrderDuplicate(e)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Payment for this order already exists");
            }
            throw e;
        }
    }

    private CreatePaymentResult replay(UUID merchantId, String idemKey, String requestHash) {
        IdempotencyStore.StoredKey stored = idempotencyStore.find(merchantId, idemKey);

        if (!stored.requestHash().equals(requestHash)) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Idempotency-Key was already used with a different request");
        }
        if (!"COMPLETED".equals(stored.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Request with this Idempotency-Key is still being processed");
        }

        PaymentResponse body = jsonMapper.readValue(stored.responseBody(), PaymentResponse.class);
        return new CreatePaymentResult(stored.responseStatus(), body, true);
    }

    private boolean isOrderDuplicate(DataIntegrityViolationException e) {
        String message = e.getMostSpecificCause().getMessage();
        return message != null && message.contains("uq_payment_merchant_order");
    }

    @Transactional(readOnly = true)
    public PaymentResponse getPayment(String apiKey, UUID paymentId) {
        Merchant merchant = authenticate(apiKey);

        Payment payment = paymentRepository
                .findByPaymentIdAndMerchantId(paymentId, merchant.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Payment not found"));
        return PaymentResponse.from(payment);
    }
}
