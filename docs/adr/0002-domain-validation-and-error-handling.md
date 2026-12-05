# 0002. Domain validation: validating constructors and unchecked exceptions

- Status: Accepted
- Date: 2026-12-04

## Context

The ledger is the part of the system where a wrong value costs money. Its rules are
invariants, for example:

- A journal entry balances per asset (the postings of each asset sum to zero).
- An entry has at least two postings, and no posting has a zero amount.
- Every posting has an account, an asset and an amount.
- An amount has no more decimal places than its asset allows.

Two facts about this codebase shape how failures should be reported:

- Journal entries are built by our own code (the order service, the execution consumer),
  not directly from user input. A malformed entry is therefore a bug in the caller, and
  there is nothing the caller can usefully do except stop.
- Order state, the ledger entry and the outbox row are written in one database
  transaction. A failure has to abort that transaction. Spring rolls a transaction back
  on an unchecked exception by default.

The domain layer must also stay free of Spring imports.

## Decision

1. **Invariants are enforced at construction.** Domain value types and entries are
   records with a validating compact constructor. An invalid instance can never exist,
   so code that holds one does not re-check it.
2. **Failures are unchecked exceptions.**
   - Missing fields: `Objects.requireNonNull` (a `NullPointerException` with a message).
   - Broken rules (unbalanced, too few postings, zero amount, too many decimals):
     `IllegalArgumentException`, or a domain-specific `RuntimeException` subclass if
     callers need to tell the cases apart.
3. **Immutability supports the invariant.** Collections are copied defensively
   (`List.copyOf`) so the caller cannot change an entry after it was validated, and
   there are no mutators.
4. **Result types belong at the edge.** Validation of untrusted input (the REST API,
   pre-trade risk checks such as insufficient funds) may return a result or an error
   response, because there a failure is an expected outcome the caller branches on.
5. **The domain has no framework imports.** It uses only JDK exceptions or its own.

## Alternatives considered

- **Return a result instead of throwing.** Fits expected failures, but here a caller
  can ignore the result, the surrounding transaction must be aborted by hand, and
  there is more ceremony in Java. It would make a bug look like a normal outcome.
- **Private constructor plus static factory.** Equivalent safety if the constructor is
  really private, but a public constructor beside the factory lets callers bypass
  validation, and a record's compact constructor needs no extra method.
- **Construct first, call `validate()` after.** Allows an invalid object to exist and
  be passed around before anyone checks it. Rejected.
- **Checked exceptions.** Force every caller to handle something they cannot recover
  from, and they do not roll back a Spring transaction by default.

## Consequences

- A bug that builds a bad entry fails immediately and loudly, and rolls the whole
  transaction back, so no half-written state or ledger rows are left behind.
- Tests assert on the exception type (`assertThatThrownBy`), and each rule gets its own
  test.
- Exceptions that reach the HTTP edge mean a bug, not bad input, so the edge must
  validate and return 4xx before calling the domain. Domain exception messages must not
  be returned to clients as they are.
- If a later feature builds entries from many untrusted items at once (for example a
  bulk import) and needs per-item failure reporting, revisit this decision for that
  path only.

## Not decided here

- The rounding policy for ledger amounts is in
  [ADR 0003](0003-strict-ledger-amounts.md); how fee and price code round is not decided
  yet.
- The sign convention of a posting (signed amount or direction plus positive amount).
