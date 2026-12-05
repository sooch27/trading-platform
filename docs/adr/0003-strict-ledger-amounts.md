# 0003. Strict ledger amounts: reject extra decimals, never round

- Status: Accepted
- Date: 2026-12-04

## Context

Each asset allows a fixed number of decimal places (its scale): for example USD allows 2
and BTC allows 8. Amounts reaching the ledger can have more decimals than that, for example
a fee of 0.1% on 5.00 is 0.005. The ledger has to decide what to do with them.

Rounding inside the ledger would hide upstream calculation bugs, make the rounding mode an
invisible part of a constructor, and let displayed amounts disagree with stored ones. It
could also make an unbalanced entry look balanced (-100.004 and +100.00 both round to a
balanced pair).

## Decision

- An asset owns its scale. A ledger amount is accepted if it has the asset's scale or
  fewer decimals, and is normalised to the asset's scale (`100.0` USD becomes `100.00`).
- An amount with more decimals than the asset's scale is **rejected** (unchecked
  exception, see [ADR 0002](0002-domain-validation-and-error-handling.md)). The ledger
  never rounds.
- Rounding happens in the code that computes an amount (fees, interest, price times
  quantity, conversions), once, with an explicit `RoundingMode`, and the same rounded
  value is posted to both sides of an entry.

## Consequences

- Callers must round before posting, so every rounding decision is visible where the
  business rule lives.
- Stored and displayed ledger amounts always agree, and entries balance exactly.
- Prices and rates may carry more precision than ledger amounts, because they are not
  ledger amounts.
- The rounding modes for fees and quantities are still to be decided in a later ADR when
  that code exists.
