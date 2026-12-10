# Build journal: M5-core (Go matching engine)

What was built, in order, and why. Decisions in full live in [adr/](adr/); language points are in
[idioms-go.md](idioms-go.md). These two files fold into `build-journal.md` and `idioms.md` once
the branch that introduced those is merged.

## 1. Scaffold and CI (PR #2, PR #4; Who: Claude)

- Module in `exchange/` with two packages: `orderbook` (one symbol, no concurrency) and `engine`
  (all the concurrency). The split keeps the book deterministic and lets both engines share it.
- `make check` runs vet, tests with `-race` and a format check, locally and in CI.
- Benchmark harness that skips until an engine is registered.

## 2. Design: numbers and output (ADR 0009, Proposed)

- Prices are `int64` ticks and quantities `int64` lots, as named types. Standard library only,
  and matching needs just comparison and subtraction.
- A `Trade` records one match. A `Result` tells the incoming order's owner what happened.

## 3. Types and validation (`types.go`; Who: Claude composed the declarations and `Validate`, I typed and adapted; `String()` mine)

- `Side`, `OrderType` and `Status` start at 1, so a forgotten field is invalid rather than "Buy".
- `Validate` has a value receiver, since it only reads, and returns sentinel errors that callers
  test with `errors.Is`.
  ```go
  switch o.Type {
  case Limit, IOC: // needs a price above 0
  case Market:     // price must be 0
  default:         // unknown types are rejected
  }
  ```
- Nothing calls `Validate` yet. The book or engine must, before accepting an order.

## 4. Tests (`types_test.go`; Who: Claude composed the table, I typed it and proposed further cases)

- One valid order, and each case changes one thing, so a failure has one cause.
- One case per rule, with both sides of a boundary (zero and negative), unset and out-of-range
  enum values, and the valid cases, so a `Validate` that rejects everything fails.
- Review found the market-price rule untested: removing it left the tests green. Added
  `market with price`, and checked on a scratch copy that removing the rule now fails.
