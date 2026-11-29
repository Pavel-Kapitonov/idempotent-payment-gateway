ALTER TABLE acquirer.test_card ALTER COLUMN balance TYPE BIGINT USING (balance * 100)::bigint;
ALTER TABLE acquirer.operation ALTER COLUMN amount  TYPE BIGINT USING (amount  * 100)::bigint;
ALTER TABLE merchant.product   ALTER COLUMN price   TYPE BIGINT USING (price   * 100)::bigint;