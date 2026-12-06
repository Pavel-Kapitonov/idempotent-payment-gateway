package com.payment.payments.gateway.repository;

import com.payment.payments.gateway.entity.Payment;
import com.payment.payments.gateway.entity.PaymentStatus;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {
    Optional<Payment> findByPaymentIdAndMerchantId(UUID paymentId, UUID merchantId);
    List<Payment> findByStatusAndUpdatedAtBefore(PaymentStatus status, Instant before);
}
