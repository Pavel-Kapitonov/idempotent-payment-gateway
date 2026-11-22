package com.payment.payments.gateway.repository;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public class IdempotencyStore {

    public record StoredKey(long id, String requestHash, String status,
                            Integer responseStatus, String responseBody) {
    }

    private final JdbcClient jdbc;

    public IdempotencyStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Long> claim(UUID merchantId, String idemKey, String requestHash) {
        return jdbc.sql("""
                        INSERT INTO gateway.idempotency_key (merchant_id, idem_key, request_hash, expires_at)
                        VALUES (:merchantId, :idemKey, :requestHash, now() + interval '24 hours')
                        ON CONFLICT (merchant_id, idem_key) DO NOTHING
                        RETURNING idempotency_key_id
                        """)
                .param("merchantId", merchantId)
                .param("idemKey", idemKey)
                .param("requestHash", requestHash)
                .query(Long.class)
                .optional();
    }

    public StoredKey find(UUID merchantId, String idemKey) {
        return jdbc.sql("""
                        SELECT idempotency_key_id, request_hash, status, response_status,
                        CAST(response_body AS text) AS response_body
                        FROM gateway.idempotency_key
                        WHERE merchant_id = :merchantId AND idem_key = :idemKey
                        """)
                .param("merchantId", merchantId)
                .param("idemKey", idemKey)
                .query((rs, rowNum) -> new StoredKey(
                        rs.getLong("idempotency_key_id"),
                        rs.getString("request_hash"),
                        rs.getString("status"),
                        (Integer) rs.getObject("response_status"),
                        rs.getString("response_body")))
                .single();
    }

    public void complete(long id, UUID paymentId, int responseStatus, String responseBody) {
        jdbc.sql("""
                UPDATE gateway.idempotency_key
                SET status = 'COMPLETED',
                    payment_id = :paymentId,
                    response_status = :responseStatus,
                    response_body = CAST(:responseBody AS jsonb)
                WHERE idempotency_key_id = :id
                """)
                .param("paymentId", paymentId)
                .param("responseStatus", responseStatus)
                .param("responseBody", responseBody)
                .param("id", id)
                .update();
    }
}
