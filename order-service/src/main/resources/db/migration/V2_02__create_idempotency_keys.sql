CREATE TABLE idempotency_keys (
    account_id uuid NOT NULL,
    idempotency_key text NOT NULL,
    request_hash text NOT NULL,
    order_id uuid NOT NULL REFERENCES orders (id),
    response_status smallint NOT NULL,
    response_body jsonb NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (account_id, idempotency_key)
);