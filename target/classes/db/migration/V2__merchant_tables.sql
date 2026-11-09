CREATE TABLE merchant.product (
    product_id BIGSERIAL PRIMARY KEY,
    name TEXT NOT NULL,
    stock INT NOT NULL CHECK (stock >= 0),
    price NUMERIC(12, 2) NOT NULL CHECK (price > 0)
);

CREATE TABLE merchant.orders (
    order_id BIGSERIAL PRIMARY KEY,
    status TEXT NOT NULL DEFAULT 'NEW',
    total_amount BIGINT NOT NULL CHECK (total_amount > 0),
    gateway_payment_id UUID,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE merchant.order_item (
    order_id BIGINT NOT NULL REFERENCES merchant.orders(order_id),
    product_id BIGINT NOT NULL REFERENCES merchant.product(product_id),
    quantity INT NOT NULL CHECK (quantity > 0),
    unit_price BIGINT NOT NULL CHECK (unit_price > 0),
    PRIMARY KEY (order_id, product_id)
);