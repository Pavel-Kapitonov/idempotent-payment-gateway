CREATE TABLE acquirer.test_card (
    card_id BIGSERIAL PRIMARY KEY,
    last4 CHAR(4) NOT NULL,
    exp_month SMALLINT NOT NULL CHECK (exp_month BETWEEN 1 AND 12),
    exp_year SMALLINT NOT NULL,
    cvv_hash TEXT NOT NULL,
    holder_name TEXT NOT NULL,
    balance NUMERIC(12, 2) NOT NULL CHECK (balance >= 0),
    pan_hash TEXT NOT NULL UNIQUE,
    behavior TEXT NOT NULL DEFAULT 'NORMAL'
             CHECK (behavior IN ('NORMAL', 'DECLINE', 'TIMEOUT', 'SLOW')),
    created_at TIMESTAMPTZ DEFAULT now()
);

CREATE TABLE acquirer.operation (
    operation_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    gateway_transaction_id UUID NOT NULL UNIQUE,
    card_id BIGINT REFERENCES acquirer.test_card(card_id),
    amount NUMERIC(12, 2) NOT NULL CHECK (amount > 0),
    status TEXT NOT NULL CHECK (status in ('APPROVED', 'DECLINED')),
    error_code TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

