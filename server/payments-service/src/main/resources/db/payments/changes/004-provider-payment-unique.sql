CREATE UNIQUE INDEX uq_payments_provider_payment ON payments (method, provider_payment_id) WHERE provider_payment_id IS NOT NULL;
