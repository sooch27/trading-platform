CREATE TABLE orders (
    id uuid PRIMARY KEY,
    account_id uuid NOT NULL,
    symbol text NOT NULL, side text NOT NULL,
    quantity numeric NOT NULL, limit_price numeric NOT NULL,
    filled_quantity numeric NOT NULL DEFAULT 0,
    status text NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT orders_side_valid   CHECK (side IN ('BUY','SELL')),
    CONSTRAINT orders_status_valid CHECK (status IN ('NEW','ACCEPTED','CANCELLED','REJECTED')),
    CONSTRAINT orders_quantity_pos CHECK (quantity > 0),
    CONSTRAINT orders_quantity_scale CHECK (scale(quantity) <= 8),
    CONSTRAINT orders_price_pos    CHECK (limit_price > 0),
    CONSTRAINT orders_price_scale  CHECK (scale(limit_price) <= 2),
    CONSTRAINT orders_filled_range CHECK (filled_quantity >= 0 AND filled_quantity <= quantity),
    CONSTRAINT orders_filled_scale CHECK (scale(filled_quantity) <= 8)
);
CREATE INDEX orders_account_created_idx ON orders (account_id, created_at DESC);