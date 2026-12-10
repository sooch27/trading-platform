# 0008. Order holds: tagged journal entries and a row lock on the available account

- Status: Accepted
- Date: 2026-12-09

## Context

Placing an order must reserve the customer's money, so that two orders cannot spend the same
funds. The ledger is append-only and balances are derived
([ADR 0007](0007-derived-ledger-balances.md)), which causes two problems:

- A hold is "read the balance, check it, write postings". Two concurrent holds can both read
  the same balance, both pass the check and both write. Their postings are new rows, so
  Postgres sees no write conflict. `@Transactional` makes each hold atomic, but does not
  stop this.
- Releasing a hold later needs to know how much of the `held` balance belongs to which order.

## Decision

1. **A hold is an ordinary journal entry** that moves the amount from the customer's
   `available` account to their `held` account. The amount must be positive.
2. **The entry carries the order.** `journal_entry` has a nullable `order_id`. The remaining
   hold for an order is the sum of the postings on the `held` account in entries with that
   `order_id`. There is no separate holds table.
3. **Lock, then read, then write.** The hold takes `SELECT ... FOR NO KEY UPDATE` on the
   `available` account row, then reads the balance, then posts, all in one transaction. A
   second hold on the same account waits at the lock until the first commits. Every
   operation that checks a balance and then moves money out takes this lock first.
4. **The isolation level stays `READ COMMITTED`.** Each statement sees what was committed
   when it started, so the balance query that runs after the lock sees the previous holder's
   postings.
5. **The lock cannot be taken outside a transaction.** The repository method uses
   `Propagation.MANDATORY`, because a lock taken in autocommit mode is released at once.
6. **An order's held amount never goes negative.** `release(orderId)` will take no amount and
   release whatever remains, so that a repeated release moves nothing. Release is not built
   yet.

## Alternatives considered

- **`SERIALIZABLE` with retries.** Correct without an explicit lock, but every caller would
  need to retry aborted transactions.
- **`REPEATABLE READ`.** Not enough, and it breaks this design: the snapshot is taken when
  the lock statement starts, before any wait, so the waiting transaction would not see the
  new postings.
- **A stored balance updated with a condition.** Gives concurrent writers a row to collide
  on, but goes against the append-only, derived-balance design.
- **`FOR UPDATE`.** Stronger than needed: it would also block the foreign-key checks of
  unrelated postings that reference the account. `FOR NO KEY UPDATE` does not.

## Consequences

- Holds on the same account run one at a time. Holds on different accounts do not block each
  other. Throughput is unmeasured.
- Only one row is locked per operation. An operation that locks several accounts would need a
  fixed lock order to avoid deadlocks.
- The protection is a convention. `LedgerService.post` takes no lock and checks no balance,
  so a new caller that skips the lock can still overdraw the account.
- This covers the overdraft question in ADR 0007 for holds only.
- [`HoldServiceIntegrationTest`](../../order-service/src/test/java/com/trading/orderservice/application/HoldServiceIntegrationTest.java)
  runs twenty concurrent holds against funds for ten. It failed when the lock was removed.

## Known gaps

- **A repeated hold is not rejected.** Calling `hold` twice with the same `orderId` holds the
  money twice. This needs a unique constraint before holds are driven by retried requests.
- **Account roles are not checked.** Nothing verifies that the two accounts are the
  `available` and `held` accounts of the same customer.
- **No database backstop against a double release.** Deferred to M2 or M4.
