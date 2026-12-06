# 0005. Immutable order with a strict state machine

- Status: Accepted
- Date: 2026-12-05

## Context

Orders move through states (`NEW`, `ACCEPTED`, later fills and cancels). Two requests
can race on the same order, and clients retry requests with the same `Idempotency-Key`.

## Decision

1. **`Order` is an immutable record.** A transition returns a new `Order` or throws, so a
   concurrent caller never sees a half-updated order. Persistence guards concurrent
   writes with optimistic locking (a version column) in the adapter layer.
2. **The transition table lives in `OrderStatus.allowedNext()`.** `Order` has one private
   `transitionTo` that checks it. Illegal transitions throw `IllegalStateException`
   (ADR 0002).
3. **The domain is strict.** `cancel()` on a cancelled order throws; there are no silent
   no-ops in the state machine.
4. **Idempotency belongs to the application layer.** The same `Idempotency-Key` returns
   the stored response without calling the domain. A new key on an already-cancelled
   order is a conflict (409). The unique constraint on the key is the enforcement.

## Consequences

- Retries are safe without leniency in the state machine, and a double-cancel bug stays visible.
- Each transition allocates a new object, which is acceptable at this scale; no performance claim is made.
- The adapter layer must map the version column and translate optimistic-lock failures.
