# Build journal

What was built, in order, and why. Add an entry when each piece lands.
Decisions in full live in [adr/](adr/); language points live in [idioms.md](idioms.md).

"Who" records who typed the code. Entries before 2026-12-06 are reconstructed from git
history and ADRs, so they leave authorship to `AI-USAGE.md`.

## M0 – Setup (2026-12-04)

- Monorepo, Gradle, Docker Compose, Testcontainers base test, CI (`2bb9103`).
- Java 21 and Spring Boot 4.1.3, pinned so the build does not depend on the local JDK (ADR 0001).

## M1 – Ledger (from 2026-12-04, in progress on its own branches)

1. **`JournalEntry`** (`b6ec3ef`, `36dbe8a`). Invariants are checked in the compact
   constructor, so an unbalanced entry cannot exist (ADR 0002).
   ```java
   totals.merge(posting.asset(), posting.amount(), BigDecimal::add); // then each total must be zero
   ```
2. **Strict amounts and fixed assets.** Excess decimals are rejected, never rounded (ADR 0003).
   USD and EUR have scale 2, BTC has 8 (ADR 0004).
3. **Account ownership rules** (`146921e`).
4. **`PostingAccountValidator`** (`5b2b80c`): every posting must name a known account with a matching asset.

## M2 – Orders, idempotency, outbox (from 2026-12-05)

### 1. Order and state machine (`9feda3f`, `4228acc`; authorship: see `AI-USAGE.md`)
Immutable record; a transition returns a new order or throws (ADR 0005). Immutability means
no caller sees a half-updated order. It does not by itself stop two writers: see step 5.

### 2. `cancel()` and `reject()` (`3177479`; Who: Claude, tests and code)
```java
case NEW -> EnumSet.of(ACCEPTED, CANCELLED, REJECTED);
case ACCEPTED -> EnumSet.of(CANCELLED);
case CANCELLED, REJECTED -> EnumSet.noneOf(OrderStatus.class);
```
Cancel is allowed from `NEW` so a slow exchange ack cannot make a cancel fail.
A second cancel throws; retry safety comes from idempotency keys, not a lenient domain.

### 3. Identity (`7b9b8ab`; Who: Claude, tests, code and ADR draft)
`OrderId` is a UUIDv7 created outside the database and passed into `Order.place(...)`.
The id exists before any insert, and tests can use a fixed one (ADR 0006, still "Proposed").

### 4. Migrations (`a806399`; Who: SQL typed by me from Claude's reference; schema test by Claude)
- `numeric` plus `CHECK (scale(x) <= n)`: `numeric(p,s)` would round silently.
- Idempotency is the primary key `(account_id, idempotency_key)`, so concurrent retries cannot both insert.
- Outbox: `published_at` is kept for audit; a partial index covers unpublished rows.
- The `filled_quantity` scale check was missed at first; Claude added it in `09450c2`.

### 5. Order repository (`09450c2`; Who: Claude, tests and code)
`OrderRepository` is a port: the application owns the interface, `JdbcOrderRepository` implements it.
```sql
UPDATE orders SET status = :status, filled_quantity = :filled, version = version + 1, updated_at = now()
WHERE id = :id AND version = :version   -- 0 rows: someone else changed it
```
- `Versioned<T>` carries the version so `Order` stays free of persistence details.
- `JdbcClient` keeps that `WHERE` clause visible.
- Separate `insert` and `update`: only update has an expected version.

### 6. `DuplicateOrderException` (2026-12-07; Who: Claude)
The port had promised Spring's `DuplicateKeyException`. The adapter now translates it, so
the contract names no framework type.

### 7. Idempotency repository (2026-12-07; Who: Claude, test and code)
Stores, per `(account_id, key)`, the request hash and the first response, so a retry can be replayed.
```sql
INSERT INTO idempotency_keys (...) VALUES (..., CAST(:responseBody AS jsonb))
```
The order's primary key cannot do this job: each retried request would get a new `OrderId`.
Not yet covered: duplicate-key behaviour, and `jsonb` reformatting the stored body.

### Still to do
Outbox repository, ledger hold, place/cancel service in one transaction,
controllers, Kafka publisher, crash and concurrency tests, wrap-up.

### How we worked (honest note)
Tests were written before code, but in batches, and the "red" was usually a compile error
rather than a failing assertion. That is test-first, not one-test-at-a-time TDD.

## M3 – Risk
_(not started)_

## M4 – Executions, positions, reconciliation
_(not started)_

## M5-core – Go matching engine
Go module scaffolded (`9c9f73e`) and added to CI (`dcc70d4`). Add entries from that branch as it progresses.

## M5 and later
_(not started)_
