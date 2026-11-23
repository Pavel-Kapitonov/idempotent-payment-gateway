package com.payment.payments.acquirer.entity;

import com.payment.payments.acquirer.entity.OperationStatus;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.EnumType;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "operation", schema = "acquirer")
@Getter
@Setter
@NoArgsConstructor
public class Operation {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "operation_id")
    private UUID id;

    @Column(name = "gateway_transaction_id", nullable = false, unique = true)
    private UUID gatewayTransactionId;

    @Column(name = "card_id")
    private Long cardId;

    @Column(name = "amount", nullable = false)
    private long amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private OperationStatus status;

    @Column(name = "error_code")
    private String errorCode;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;
}
