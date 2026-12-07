# 0006. Order identity: domain-generated UUIDv7, version held by the adapter

- Status: Proposed (draft by Claude; edit and accept)
- Date: 2026-12-06

## Context

Every order needs an identity before it is stored: the idempotency record, the outbox
event and the ledger hold all refer to it, and they are written in the same transaction as
the order. Concurrent requests can also load the same order and save conflicting
transitions, so a save must detect that the order changed since it was loaded.

## Decision

1. **The id is generated in the application layer, not by the database.** `OrderId`
   wraps a `UUID`; `OrderId.newId()` creates it, and the service passes it to
   `Order.place(...)`. The domain never calls the database for an id, and tests pass a
   fixed id, so assertions are deterministic.
2. **UUIDv7 (time-ordered), not v4.** Java 21 has no built-in v7 generator, so `newId()`
   builds one (48-bit millisecond timestamp, version and variant bits, random rest).
   Roughly time-ordered keys keep Postgres B-tree inserts close to append-only; random v4 keys
   scatter them. This is the expected behaviour of the format, not a measured claim for
   this system.
3. **`OrderId` rejects `null` (`NullPointerException`) and the nil UUID
   (`IllegalArgumentException`)**, per ADR 0002. The nil UUID usually means an
   uninitialized value, so it fails at construction.
4. **The `version` column is not part of `Order`.** The repository adapter returns a
   wrapper such as `Versioned<Order>(order, version)` and saves with
   `UPDATE ... WHERE id = ? AND version = ?`. Zero rows updated means a concurrent
   change; the adapter throws an optimistic-lock exception (ADR 0005).
5. **The primary key on `id` prevents storing one order twice.** It does not handle client
   retries, because each request gets a new id. Retries are handled by the unique
   `(account_id, idempotency_key)`; no check-then-insert in code.

## Consequences

- Ids exist before any insert, so the order, idempotency record and outbox event can be
  built in one transaction without a round trip.
- UUIDs are larger than a `bigserial` and harder to read in logs.
- The id timestamp reveals creation time to anyone who sees the id. Acceptable here; reconsider
  if ids become public and that matters.
- Callers of `load` and `save` must handle the wrapper and the optimistic-lock failure.
- Several ids can share a millisecond, so ordering within one millisecond is not guaranteed.
  Do not use the id as a sequence number.
