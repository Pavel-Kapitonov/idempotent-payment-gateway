ALTER TABLE merchant.orders
    ALTER COLUMN created_at SET DEFAULT now();
