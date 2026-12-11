# 0010. Order book data structures

- Status: Proposed
- Date: 2026-12-11

## Context

An order book for one symbol must answer these questions quickly:

- What is the best bid and the best ask?
- Which order is first in line at a price?
- Where is the order with this ID, so that it can be cancelled?

Go's standard library has no ordered map (Java's `TreeMap`) and no typed linked hash map
(Java's `LinkedHashMap`). The engine is limited to the standard library for now.

## Decision

**Each side of the book** (bids and asks) holds:

- `map[Price]*priceLevel`, to find the queue at a price.
- A `[]Price` kept sorted ascending, holding the same prices. The best bid is the last element
  and the best ask is the first. A price is inserted with a binary search when its level is
  created, and removed when the level empties.

**Each price level** is a doubly linked list of `*restingOrder`, oldest first. New orders join
at the tail and matching takes from the head. The list is written by hand.

**The book** also holds one `map[OrderID]*restingOrder` over all orders. Each resting order
points back to its level, so a cancel finds the order by ID and unlinks it using `prev` and
`next`, without searching.

**Supporting choices:**

- The remaining quantity lives in the book's `restingOrder`. The caller's `Order` is passed by
  value and never changes.
- `add` is unexported. `Submit`, which matches first, will be the only way in, so a limit order
  that crosses is never left resting and the book never crosses.
- `Book` is not safe for concurrent use. One goroutine owns each book.

## Consequences

- Finding a level, reading the best price, taking the first order and unlinking a cancelled
  order are constant-time.
- Adding or removing a price level searches the slice and shifts the elements after it, so the
  cost grows with the number of levels. This has not been measured. Revisit it with the
  benchmarks and profile.
- The map and the slice must hold the same prices. Code that creates a level adds to both, and
  cancel and matching must remove an emptied level from both. If they disagree, the best price
  can point at a level with no orders.
- The best ask is at the front, so removing it shifts the whole slice unless the code reslices.
  Keeping both sides ascending keeps the code the same for each. Storing asks descending would
  put the best price last on both sides. Revisit if the profile points here.
- The list has edge cases (head, tail, the only order). Tests must walk it in both directions.
- A `bookSide` must be used through a pointer. Copying it copies the slice header but shares
  the map, and the copy then loses later changes to the slice.

## Alternatives considered

- **A map only, scanning for the best price:** adding a level is cheaper and there is one
  structure to keep consistent. Reading the best price then checks every level, and matching
  reads it for every incoming order.
- **A heap of prices (`container/heap`):** the best price is easy to read, but removing a price
  from the middle after a cancel needs each price's position tracked.
- **A balanced tree or skip list written by hand:** ordered inserts and removals without
  shifting, at the cost of much more code to write and test.
- **A slice for each queue:** cancelling from the middle scans and shifts. Marking an order
  cancelled and skipping it later makes cancel cheaper, but dead entries pile up at quiet
  prices and an empty level is harder to detect.
- **`container/list`:** stores values as `any`, so every read needs a type assertion.
