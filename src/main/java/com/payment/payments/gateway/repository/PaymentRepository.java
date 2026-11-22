package com.payment.payments.gateway.repository;

import com.payment.payments.gateway.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {
    Optional<Payment> findByPaymentIdAndMerchantId(UUID paymentId, UUID merchantId);
}
