package com.payment.payments.gateway.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import com.payment.payments.gateway.entity.*;
import com.payment.payments.gateway.bank.BankClient;
import com.payment.payments.gateway.repository.PaymentEventRepository;
import com.payment.payments.gateway.repository.PaymentRepository;
import com.payment.payments.gateway.repository.PaymentTransactionRepository;
import com.payment.payments.gateway.repository.PaymentTransactionRepository;
import com.payment.payments.gateway.dto.CardForm;

import java.util.Optional;
import java.util.UUID;


@Service
public class PayService {
    public record Attempt(UUID transactionId, long amount) {}
    public record PayResult(PaymentStatus status, String returnUrl) {}

    private final PaymentRepository payments;
    private final PaymentTransactionRepository transactions;
    private final PaymentEventRepository events;
    private final BankClient bank;
    private final TransactionTemplate tx;

    public PayService(PaymentRepository payments, PaymentTransactionRepository transactions,
                      PaymentEventRepository events, BankClient bank, TransactionTemplate tx) {
        this.payments = payments;
        this.transactions = transactions;
        this.events = events;
        this.bank = bank;
        this.tx = tx;
    }

    public Payment getPayment(UUID id) {
        return payments.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found"));
    }

    public PayResult pay(UUID paymentId, CardForm card) {
        Attempt attempt = begin(paymentId, card);

        Optional<BankClient.AuthResponse> answer = bank.authorize(
                new BankClient.AuthRequest(attempt.transactionId(), card.pan(),
                        card.expMonth(), card.expYear(), card.cvv(), attempt.amount()));
        return finish(paymentId, attempt.transactionId(), answer);
    }

    private Attempt begin(UUID paymentId, CardForm card) {
        try {
            return tx.execute(status -> {
                Payment p = getPayment(paymentId);
                if (p.getStatus() != PaymentStatus.PENDING) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "Payment is already being processed or completed");
                }
                p.setStatus(PaymentStatus.PENDING);
                p.setCardLast4(card.pan().substring(card.pan().length() - 4));
                p.setCardBin(card.pan().substring(0, 6));
                p.setCardBrand(brand(card.pan()));
                payments.saveAndFlush(p);

                PaymentTransaction t = new PaymentTransaction();
                t.setPaymentId(p.getPaymentId());
                t.setType(TransactionType.AUTH);
                t.setAmount(p.getAmount());
                t.setStatus(TransactionStatus.PENDING);
                transactions.saveAndFlush(t);

                events.save(new PaymentEvent(p.getPaymentId(), PaymentStatus.CREATED,
                        PaymentStatus.PENDING, "CARD_SUBMITTED"));
                return new Attempt(t.getPaymentId(), p.getAmount());
            });
        } catch (OptimisticLockingFailureException | DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Payment is already being processed");
        }
    }

    private PayResult finish(UUID paymentId, UUID transactionId,
                             Optional<BankClient.AuthResponse> answer) {
        return tx.execute(status -> {
           Payment p = getPayment(paymentId);
           if (answer.isEmpty() || p.getStatus() != PaymentStatus.PENDING) {
               return new PayResult(p.getStatus(), p.getReturnUrl());
           }
           BankClient.AuthResponse r = answer.get();
           boolean approved = "APPROVED".equals(r.status());

           PaymentTransaction t = transactions.findById(transactionId).orElseThrow();
           t.setStatus(approved ? TransactionStatus.SUCCESS : TransactionStatus.FAILED);
           t.setAcquirerRef(r.operationId() == null ? null : r.operationId().toString());
           t.setErrorCode(r.errorCode());

           PaymentStatus next = approved ? PaymentStatus.SUCCEEDED : PaymentStatus.FAILED;
           p.setStatus(next);
           events.save(new PaymentEvent(p.getPaymentId(), PaymentStatus.PENDING, next,
                   approved ? "ACQUIRER_APPROVED" : "ACQUIRER_DECLINED"));
           return new PayResult(next, p.getReturnUrl());
        });
    }

    private static String brand(String pan) {
        if (pan.startsWith("4")) return "VISA";
        if (pan.startsWith("5") || pan.startsWith("2")) return "MASTERCARD";
        if (pan.startsWith("22")) return "MIR";
        return "UNKNOWN";
    }
}
