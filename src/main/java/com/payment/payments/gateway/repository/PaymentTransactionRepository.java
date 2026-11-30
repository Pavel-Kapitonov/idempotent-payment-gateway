package com.payment.payments.gateway.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.payment.payments.gateway.entity.PaymentTransaction;

import java.util.UUID;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, UUID> {
}
