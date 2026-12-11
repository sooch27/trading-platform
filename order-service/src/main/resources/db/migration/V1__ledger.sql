-- Ledger schema: accounts, journal entries, postings.
-- Append-only: postings and entries are never updated or deleted (see triggers below).
-- Balances are derived from postings; there is no balance column anywhere.

CREATE TABLE ledger_account (
    id          UUID        PRIMARY KEY,
    owner_type  TEXT        NOT NULL CHECK (owner_type IN ('CUSTOMER', 'SYSTEM')),
    customer_id UUID,
    asset       TEXT        NOT NULL CHECK (asset IN ('USD', 'EUR', 'BTC')),
    purpose     TEXT        NOT NULL CHECK (purpose IN ('AVAILABLE', 'HELD', 'FEES', 'EXCHANGE_CLEARING')),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),

    -- Mirrors the LedgerAccount domain rules (ADR 0005).
    CONSTRAINT ledger_account_owner_purpose CHECK (
        (owner_type = 'CUSTOMER' AND customer_id IS NOT NULL AND purpose IN ('AVAILABLE', 'HELD'))
     OR (owner_type = 'SYSTEM'   AND customer_id IS NULL     AND purpose IN ('FEES', 'EXCHANGE_CLEARING'))
    ),

    -- Target of the posting -> account composite FK: lets the database reject an
    -- asset mismatch even if the application-level validator is bypassed.
    CONSTRAINT ledger_account_id_asset_key UNIQUE (id, asset)
);

-- One account per (customer, purpose, asset) and one per (system purpose, asset).
CREATE UNIQUE INDEX ledger_account_customer_slot
    ON ledger_account (customer_id, purpose, asset) WHERE owner_type = 'CUSTOMER';
CREATE UNIQUE INDEX ledger_account_system_slot
    ON ledger_account (purpose, asset) WHERE owner_type = 'SYSTEM';

CREATE TABLE journal_entry (
    id         UUID        PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE posting (
    id         BIGINT         GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    entry_id   UUID           NOT NULL REFERENCES journal_entry (id),
    account_id UUID           NOT NULL,
    asset      TEXT           NOT NULL,
    amount     NUMERIC(38, 18) NOT NULL CHECK (amount <> 0),

    -- Backstop for ADR 0005: the posting's asset must equal its account's asset.
    CONSTRAINT posting_account_asset_fk
        FOREIGN KEY (account_id, asset) REFERENCES ledger_account (id, asset)
);

CREATE INDEX posting_account_idx ON posting (account_id);
CREATE INDEX posting_entry_idx   ON posting (entry_id);

-- Append-only enforcement. Triggers (not just GRANTs) so it also holds for the table owner.
CREATE FUNCTION reject_ledger_mutation() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION '% on % is not allowed: the ledger is append-only', TG_OP, TG_TABLE_NAME;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER posting_append_only
    BEFORE UPDATE OR DELETE ON posting
    FOR EACH ROW EXECUTE FUNCTION reject_ledger_mutation();
CREATE TRIGGER posting_no_truncate
    BEFORE TRUNCATE ON posting
    FOR EACH STATEMENT EXECUTE FUNCTION reject_ledger_mutation();
CREATE TRIGGER journal_entry_append_only
    BEFORE UPDATE OR DELETE ON journal_entry
    FOR EACH ROW EXECUTE FUNCTION reject_ledger_mutation();
