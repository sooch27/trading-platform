# 0009. Integer ticks and lots, and trades separate from order results

- Status: Proposed
- Date: 2026-12-09

## Context

The Go matching engine needs a representation for prices and quantities, and a shape for what it
returns after an order is submitted. The Java services use `BigDecimal` for money. Go's standard
library has no decimal type, and the engine is limited to the standard library for now.

## Decision

**Numbers.** Prices are `int64` ticks and quantities are `int64` lots, as the named types `Price`
and `Qty`. With a tick of 0.01, a price of 101.25 is 10125. `BigDecimal` stays in Java.

**Output.** The engine reports two different things:

- A `Trade` for each match between a resting (maker) order and the incoming (taker) order: both
  order IDs, the maker's price, the quantity and a sequence number.
- One `Result` for the incoming order: status, filled quantity, remaining quantity and its trades.

An incoming order that matches two resting orders produces two trades and one result. A maker's
owner learns of a fill from the trade.

## Consequences

- Matching compares and subtracts integers, so it is exact.
- The compiler rejects passing a `Qty` variable where a `Price` is expected. Untyped constants
  such as `5` still convert to either type.
- Named types have the same representation as `int64`. The cost is an explicit conversion where
  the two are combined.
- Named types do not prevent overflow: arithmetic wraps silently. Matching never multiplies price
  by quantity; code that computes a notional value must check for overflow.
- Connecting to Java in M5 needs a tick size and lot size for each symbol, and conversion at the
  boundary that rejects values that are not a whole number of ticks or lots.
- Sequence numbers, not timestamps, order the trades, so the same commands give the same output.
- Per-order execution reports for makers are not produced yet. They can be derived from trades
  when Kafka is added.

## Alternatives considered

- **`float64`:** cannot represent most decimal fractions exactly.
- **`math/big`:** exact, but more machinery than comparing and subtracting needs.
- **A third-party decimal library:** outside the standard-library limit.
- **One execution report type for everything:** mixes the record of a match with the state of one
  order.
