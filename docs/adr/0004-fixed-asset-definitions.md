# 0004. Fixed asset definitions

- Status: Accepted
- Date: 2026-12-05

## Context

Ledger postings carry an asset and an amount. The asset determines the permitted
decimal scale, and journal entries balance separately for each asset.

The initial `Asset` record let a caller supply both a code and a scale without validation. This
allows conflicting definitions such as `USD` with scales 2 and 3. Because the
record's value equality includes both fields, those definitions are also treated
as different assets when postings are grouped.

## Decision

For M1, use a fixed, authoritative set of asset definitions in code:

| Asset | Scale |
|---|---:|
| USD | 2 |
| EUR | 2 |
| BTC | 8 |

An asset code must have exactly one scale. Callers must not be able to create
another definition for that code or supply an unsupported asset as though it
were valid. The concrete Java representation remains an implementation choice.

The scales are ledger precision, not necessarily trading venue order increments.

Ledger amounts still follow [ADR 0003](0003-strict-ledger-amounts.md): reject
excess decimal places rather than rounding.

## Consequences

- Conflicting scales cannot bypass precision checks or split one asset into
  separate balance groups.
- Adding an asset requires a code change and tests. This is acceptable for M1
  but is less flexible than a managed asset catalog.
- Tests and callers currently constructing `Asset` directly may need to change
  with the chosen representation.
- Revisit a catalog when assets need to be added without application releases.
  Any future change to an existing asset's scale requires an explicit migration
  and compatibility plan for historical postings.
