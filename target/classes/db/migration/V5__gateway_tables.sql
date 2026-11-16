CREATE TABLE gateway.merchant (
    merchant_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name TEXT NOT NULL,
    api_hash_key TEXT NOT NULL UNIQUE,
    webhook_url TEXT NOT NULL,
    webhook_secret TEXT NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ DEFAULT now()
);

CREATE TABLE gateway.payment (
    payment_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    merchant_id UUID NOT NULL REFERENCES gateway.merchant(merchant_id),
    merchant_order_id TEXT NOT NULL,
    amount BIGINT NOT NULL CHECK (amount > 0),
    currency CHAR(3) NOT NULL DEFAULT 'RUB',
    status TEXT NOT NULL DEFAULT 'CREATED'
           CHECK (status IN ('CREATED', 'PENDING','SUCCEEDED', 'FAILED', 'CANCELED')),
    return_url TEXT NOT NULL,
    card_last4 CHAR(4),
    card_bin CHAR(6),
    card_brand TEXT,
    created_at TIMESTAMPTZ DEFAULT now(),
    updated_at TIMESTAMPTZ DEFAULT now(),
    version INT NOT NULL DEFAULT 0,
    CONSTRAINT uq_payment_merchant_order UNIQUE (merchant_id, merchant_order_id)
);

CREATE TABLE gateway.payment_transaction (
    transaction_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    payment_id UUID NOT NULL REFERENCES gateway.payment(payment_id),
    type TEXT NOT NULL CHECK (type IN ('AUTH', 'REFUND')),
    amount BIGINT NOT NULL CHECK (amount > 0),
    status TEXT NOT NULL DEFAULT 'PENDING'
           CHECK (status IN ('PENDING', 'SUCCESS', 'FAILED')),
    acquirer_ref TEXT,
    error_code TEXT,
    created_at TIMESTAMPTZ DEFAULT now(),
    updated_at TIMESTAMPTZ DEFAULT now()
);

CREATE UNIQUE INDEX uq_one_active_auth_per_payment
    ON gateway.payment_transaction (payment_id)
    WHERE type = 'AUTH' AND status IN ('PENDING', 'SUCCESS');

CREATE TABLE gateway.idempotency_key (
    idempotency_key_id BIGSERIAL PRIMARY KEY,
    merchant_id        UUID        NOT NULL REFERENCES gateway.merchant(merchant_id),
    idem_key           TEXT        NOT NULL,
    request_hash       TEXT        NOT NULL,
    status             TEXT        NOT NULL DEFAULT 'IN_PROGRESS'
                       CHECK (status IN ('IN_PROGRESS','COMPLETED')),
    payment_id         UUID        REFERENCES gateway.payment(payment_id),
    response_status    INT,
    response_body      JSONB,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at         TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_idempotency_merchant_key UNIQUE (merchant_id, idem_key)
);

CREATE TABLE gateway.payment_event (
    event_id    BIGSERIAL PRIMARY KEY,
    payment_id  UUID        NOT NULL REFERENCES gateway.payment(payment_id),
    from_status TEXT,
    to_status   TEXT        NOT NULL,
    reason      TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE gateway.webhook_delivery (
    delivery_id     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    payment_id      UUID        NOT NULL REFERENCES gateway.payment(payment_id),
    event_type      TEXT        NOT NULL,
    payload         JSONB       NOT NULL,
    status          TEXT        NOT NULL DEFAULT 'PENDING'
                    CHECK (status IN ('PENDING','DELIVERED','FAILED')),
    attempts        INT         NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_error      TEXT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    delivered_at    TIMESTAMPTZ,
    CONSTRAINT uq_webhook_payment_event UNIQUE (payment_id, event_type)
);

CREATE INDEX idx_payment_transaction_payment ON gateway.payment_transaction (payment_id);
CREATE INDEX idx_payment_event_payment       ON gateway.payment_event (payment_id);
CREATE INDEX idx_payment_pending             ON gateway.payment (updated_at) WHERE status = 'PENDING';
CREATE INDEX idx_webhook_pending             ON gateway.webhook_delivery (next_attempt_at) WHERE status = 'PENDING';