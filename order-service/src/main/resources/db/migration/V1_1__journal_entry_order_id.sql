-- Tags a journal entry with the order whose money it moves (hold, fill, release), so the
-- amount still held for an order can be derived from its postings instead of stored.
-- Nullable: transfers that belong to no order leave it empty.
-- No foreign key yet: the orders table arrives in M2.
-- Version 1.1 so it sorts before the M2 migrations (V2_01 onwards).

ALTER TABLE journal_entry ADD COLUMN order_id UUID;

CREATE INDEX journal_entry_order_idx ON journal_entry (order_id) WHERE order_id IS NOT NULL;
