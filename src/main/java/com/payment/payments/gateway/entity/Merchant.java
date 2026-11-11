package com.payment.payments.gateway.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "merchant", schema = "gateway")
@Getter
@Setter
@NoArgsConstructor
public class Merchant {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "merchant_id")
    private UUID id;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "api_hash_key", nullable = false, unique = true)
    private String apiHashKey;

    @Column(name = "webhook_url", nullable = false)
    private String webhookUrl;

    @Column(name = "webhook_secret", nullable = false)
    private String webhookSecret;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;
}
