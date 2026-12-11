# 0005. Ledger account ownership and posting assets

- Status: Accepted
- Date: 2026-12-05

## Context

The ledger needs customer accounts, such as available and held accounts, and
system accounts, such as fees and exchange clearing. Each account is associated
with an asset. A posting must not apply a different asset to that account.

The current posting contains an account ID and an asset, not the account's
metadata. A balanced entry alone cannot establish that the account exists or
that its asset matches.

## Decision

- Identify ledger accounts with UUIDs.
- Represent customer and system ownership with separate types. A customer
  owner has a customer ID; a single shared system owner does not.
- Customer accounts use the available or held purpose; system accounts use
  fees or exchange clearing. Reject other owner and purpose combinations.
- Keep an account ID in each posting rather than embedding the account.
- An account's asset is immutable after creation; use a different account for
  another asset.
- At the write boundary, resolve each account and reject unknown accounts or
  asset mismatches before writing. Perform the check and ledger write within
  the same transaction.
- Use a database constraint as a backstop against mismatches. Its exact design
  and the treatment of account metadata changes remain to be decided when
  persistence is designed.

## Consequences

- Postings remain small and do not require callers to embed account metadata.
- A `Posting` or balanced `JournalEntry` alone does not guarantee account
  existence or asset compatibility; the write path must enforce both.
- Separate owner types clarify the distinction between customer and system
  accounts but require a deliberate persistence mapping.
- These write-boundary and database checks are planned, not implemented yet.
  Their design needs integration tests, including any relevant concurrency
  cases, before persisted ledger operations are considered complete.
