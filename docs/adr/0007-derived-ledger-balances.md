# 0007. Derived ledger balances: sum of postings behind a read port

- Status: Accepted (the open questions below are not decided)
- Date: 2026-12-09

## Context

The ledger is append-only and has no balance column (see the ledger migration and
[ADR 0005](0005-ledger-account-ownership.md)). A balance is therefore always computed from
postings. Holds, pre-trade risk and the balances endpoint all depend on it, so how it is
computed, what it returns, and how it fails need to be fixed before they are built.

[ARCHITECTURE.md](../ARCHITECTURE.md) allows two strategies: the sum of all postings, or a
snapshot plus the postings after it. Three details are easy to get wrong with a plain `SUM`:

- `SUM` over zero rows is `NULL`, not zero. A new account has no postings.
- Postgres returns amounts at the column's scale (18), while an asset has its own scale
  ([ADR 0003](0003-strict-ledger-amounts.md), [ADR 0004](0004-fixed-asset-definitions.md)).
  `100.00` and `100.000000000000000000` are different `BigDecimal` values under `equals`.
- An account with no postings and an account that does not exist are different situations.

## Decision

1. **Start with the sum.** A balance is the sum of the account's signed postings, computed
   on every read. No balance is stored or cached.
2. **A read-side port.** `LedgerBalances` lives in `application`; the JDBC implementation
   lives in `adapters/persistence`. The port is small on purpose so that a snapshot-based
   implementation can replace the sum without changing callers.
3. **One query, joined to the account.** The query is a `LEFT JOIN` from `ledger_account`
   to `posting`, with `COALESCE` for the empty case. The join is needed anyway: the
   account's asset gives the scale.
4. **Strict scale.** The result is put back at the asset's scale with `setScale(scale)` and
   no `RoundingMode`. Stored amounts already have the asset's scale, so nothing should be
   rounded. If a value would be, `ArithmeticException` reports a broken invariant instead
   of silently cutting digits (the same stance as ADR 0003).
5. **Empty and unknown are different.** An existing account with no postings has balance
   zero at its scale. An id that is not in `ledger_account` throws
   `AccountNotFoundException` (unchecked, per [ADR 0002](0002-domain-validation-and-error-handling.md)).
   It is never reported as zero, so a mistyped id cannot look like an empty account.

## Consequences

- Always correct: there is no cached value to go stale or to drift from the postings.
- Cost grows with the number of postings on an account. This is unmeasured. Any claim about
  when it becomes a problem needs a benchmark or load test, not an estimate.
- Callers that need to tell "unknown account" from other failures can catch one exception
  type.
- Tests ([`JdbcLedgerBalancesTest`](../../order-service/src/test/java/com/trading/orderservice/adapters/persistence/JdbcLedgerBalancesTest.java))
  cover the zero balance at USD and BTC scales, the signed sum, isolation between accounts,
  and the unknown account. Each of five deliberate breakages (`JOIN` for `LEFT JOIN`, no
  `COALESCE`, no `setScale`, wrong exception type, unsigned sum) made at least one of them
  fail.
- The `ArithmeticException` path for an over-precise stored amount is untested; the schema
  and `Posting` make it hard to reach.

## Open questions (not decided here)

- **Overdraft.** Customer cash accounts should not go negative, while system accounts such as
  exchange clearing legitimately do. Which layer enforces it, and how (for example a row
  lock on the account taken inside the posting transaction), is to be decided with holds and
  the concurrency tests. The read port reports balances; it does not enforce limits.
- **Consistent reads across accounts.** Two separate `balanceOf` calls can disagree while a
  hold moves money between `available` and `held`. A single statement over several accounts
  (or a read-only `REPEATABLE READ` transaction) gives one snapshot. It is not implemented.
- **Snapshots.** When to move to snapshot plus later postings, and how to keep it correct
  under concurrent writes, is for a later ADR, driven by a measurement.
