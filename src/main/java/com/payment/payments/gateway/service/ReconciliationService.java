package com.payment.payments.gateway.service;

import com.payment.payments.gateway.bank.BankClient;
import com.payment.payments.gateway.entity.Payment;
import com.payment.payments.gateway.entity.PaymentEvent;
import com.payment.payments.gateway.entity.PaymentStatus;
import com.payment.payments.gateway.entity.PaymentTransaction;
import com.payment.payments.gateway.entity.TransactionStatus;
import com.payment.payments.gateway.entity.TransactionType;
import com.payment.payments.gateway.repository.PaymentEventRepository;
import com.payment.payments.gateway.repository.PaymentRepository;
import com.payment.payments.gateway.repository.PaymentTransactionRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Slf4j
@Service
public class ReconciliationService {

    private final PaymentRepository payments;
    private final PaymentTransactionRepository transactions;
    private final PaymentEventRepository events;
    private final BankClient bank;
    private final TransactionTemplate tx;
    private final long stuckAfterSeconds;
    private final long giveUpAfterSeconds;

    public ReconciliationService(PaymentRepository payments,
                                 PaymentTransactionRepository transactions,
                                 PaymentEventRepository events,
                                 BankClient bank,
                                 TransactionTemplate tx,
                                 @Value("${reconcile.stuck-after-seconds}") long stuckAfterSeconds,
                                 @Value("${reconcile.give-up-after-seconds}") long giveUpAfterSeconds) {
        this.payments = payments;
        this.transactions = transactions;
        this.events = events;
        this.bank = bank;
        this.tx = tx;
        this.stuckAfterSeconds = stuckAfterSeconds;
        this.giveUpAfterSeconds = giveUpAfterSeconds;
    }

    @Scheduled(fixedDelayString = "${reconcile.interval-ms}")
    public void run() {
        Instant threshold = Instant.now().minusSeconds(stuckAfterSeconds);
        for (Payment p : payments.findByStatusAndUpdatedAtBefore(PaymentStatus.PENDING, threshold)) {
            try {
                reconcile(p);
            } catch (RuntimeException e) {
                log.warn("Reconcile failed for payment {}: {}", p.getPaymentId(), e.getMessage());
            }
        }
    }

    private void reconcile(Payment p) {
        PaymentTransaction attempt = transactions.findFirstByPaymentIdAndTypeAndStatus(
                p.getPaymentId(), TransactionType.AUTH, TransactionStatus.PENDING).orElse(null);
        if (attempt == null) {
            log.warn("Payment {} is PENDING but has no active attempt", p.getPaymentId());
            return;
        }

        BankClient.Lookup lookup = bank.findOperation(attempt.getId());

        switch (lookup.kind()) {
            case UNAVAILABLE -> log.info("Bank unavailable, payment {} stays PENDING", p.getPaymentId());
            case FOUND -> {
                BankClient.AuthResponse r = lookup.response();
                boolean approved = "APPROVED".equals(r.status());
                settle(p.getPaymentId(), attempt.getId(),
                        approved ? PaymentStatus.SUCCEEDED : PaymentStatus.FAILED,
                        approved ? TransactionStatus.SUCCESS : TransactionStatus.FAILED,
                        r.operationId() == null ? null : r.operationId().toString(),
                        r.errorCode(),
                        approved ? "RECONCILED_APPROVED" : "RECONCILED_DECLINED");
            }
            case NOT_FOUND -> {
                long age = Duration.between(p.getUpdatedAt(), Instant.now()).getSeconds();
                if (age >= giveUpAfterSeconds) {
                    settle(p.getPaymentId(), attempt.getId(), PaymentStatus.FAILED,
                            TransactionStatus.FAILED, null, "NO_BANK_RECORD",
                            "RECONCILED_NO_BANK_RECORD");
                } else {
                    log.info("Bank has no record of payment {} yet (age {} s), waiting", p.getPaymentId(), age);
                }
            }
        }
    }

    private void settle(UUID paymentId, UUID transactionId, PaymentStatus next,
                        TransactionStatus attemptStatus, String acquirerRef,
                        String errorCode, String reason) {
        tx.executeWithoutResult(status -> {
            Payment p = payments.findById(paymentId).orElseThrow();
            if (p.getStatus() != PaymentStatus.PENDING) {
                return;
            }
            PaymentTransaction t = transactions.findById(transactionId).orElseThrow();
            t.setStatus(attemptStatus);
            t.setAcquirerRef(acquirerRef);
            t.setErrorCode(errorCode);
            p.setStatus(next);
            events.save(new PaymentEvent(p.getPaymentId(), PaymentStatus.PENDING, next, reason));
            log.info("Reconciled payment {}: PENDING -> {} ({})", paymentId, next, reason);
        });
    }
}