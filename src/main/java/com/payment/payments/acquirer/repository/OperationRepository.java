package com.payment.payments.acquirer.repository;

import com.payment.payments.acquirer.entity.Operation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;
import java.util.Optional;

public interface OperationRepository extends JpaRepository<Operation, UUID> {
    Optional<Operation> findByGatewayTransactionId(UUID gatewayTransactionId);
}
