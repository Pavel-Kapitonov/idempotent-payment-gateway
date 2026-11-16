INSERT INTO gateway.merchant (name, api_hash_key, webhook_url, webhook_secret)
VALUES (
    'Demo Shop',
    encode(sha256(convert_to('sk_test_demo_key_123', 'UTF8')), 'hex'),
    'http://localhost:8080/shop/webhook',
    'whsec_demo_secret_456'
);