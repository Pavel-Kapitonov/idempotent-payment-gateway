package com.payment.payments.acquirer.entity;

import com.payment.payments.acquirer.entity.BankBehavior;

import jakarta.persistence.*;
import org.hibernate.type.SqlTypes;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "test_card", schema = "acquirer")
@Getter
@Setter
@NoArgsConstructor
public class TestCard {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "card_id")
    private Long id;

    @Column(name = "pan_hash", nullable = false, unique = true)
    private String panHash;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "last4", nullable = false, length = 4)
    private String last4;

    @Column(name = "exp_month", nullable = false)
    private short expMonth;

    @Column(name = "exp_year", nullable = false)
    private short expYear;

    @Column(name = "cvv_hash", nullable = false)
    private String cvvHash;

    @Column(name = "holder_name", nullable = false)
    private String holderName;

    @Column(name = "balance", nullable = false)
    private long balance;

    @Enumerated(EnumType.STRING)
    @Column(name = "behavior", nullable = false)
    private BankBehavior behavior;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;
}
