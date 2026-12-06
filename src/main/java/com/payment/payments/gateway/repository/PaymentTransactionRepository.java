package com.payment.payments.gateway.repository;

import com.payment.payments.gateway.entity.TransactionStatus;
import com.payment.payments.gateway.entity.PaymentTransaction;
import com.payment.payments.gateway.entity.TransactionType;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, UUID> {
    Optional<PaymentTransaction> findFirstByPaymentIdAndTypeAndStatus(
            UUID paymentId, TransactionType type, TransactionStatus status);
}
