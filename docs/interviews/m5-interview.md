# M5 interview: Go matching engine

My answers are recorded as I wrote them. Improved answers are written by Claude Code after review.

## Design questions before the build

### 1. Plain `int64` for price and quantity, or something else? What bug does your choice prevent, and what does it cost?

**My answer**

> bigdecimal for price, and int64 for quantity?

**Improved answer**

`int64` for both: price in ticks, quantity in lots. With a tick of 0.01, a price of 101.25 is
10125. Go's standard library has no decimal type, and matching only compares and subtracts, so
integers are exact and enough. `BigDecimal` stays in the Java services, with conversion at the
boundary.

**My answer on the bug and the cost**

> overflow, not much, right?

**Improved answer**

Named types prevent mixing up price and quantity, for example by swapping two arguments or adding
one to the other. They do not prevent overflow: a `Price` wraps silently, as an `int64` does. You
were right about the cost: there is none at run time, only an explicit conversion where the two
are combined.

### 2. Is a trade the same as an execution report? If an incoming order matches two resting orders, what comes out, and who needs each item?

**My answer**

> I'm not sure. I can't decide. You decide for me.

**Decision (made by Claude Code at my request)**

They differ. A trade is one match between a resting (maker) order and an incoming (taker) order.
An execution report tells one order's owner what happened to that order. Matching two resting
orders produces two trades, plus one result for the incoming order: filled quantity, remaining
quantity and status. Each maker's owner learns of the fill from its trade. Separate per-order
report messages can be derived when Kafka is added.

### 3. Who owns an `Order` after it is submitted: pointer or value? Where does "remaining quantity" live?

**My answer**

Not answered yet.

**Follow-up:** why is it a bug in the engine step if the caller holds a pointer to an order and
reads its remaining quantity?

> idk

### 4. What would you store price levels in?

**My answer**

> idk you tell me. doesn't go have a map or dictionary?

**Decision (made by Claude Code at my request)**

Go has `map`, a hash map with no ordering, so alone it cannot give the best price without checking
every key. Each side of the book keeps a map from price to level, plus a sorted slice of the same
prices. Finding a level and reading the best price take constant time. Adding or removing a price
level shifts the slice.

### 5. How do you cancel by ID without scanning, and what do you store for each resting order?

**My answer**

> idk you tellm e

**Decision (made by Claude Code at my request)**

A map from order ID to the book's own record of the order. Each record holds its side, remaining
quantity and level, and is a node in that level's doubly linked list, so it can be unlinked
without walking the queue.

### 6. Draw `a ⇄ b ⇄ c` and list the pointer assignments to cancel `b`. What changes if you cancel `a`, and what changes if you cancel `c`?

**My answer**

> idk answer these for me or help me decide

**Decision (made by Claude Code at my request)**

Two independent questions decide everything: does the order have a neighbour before it, and one
after it?

- If it has one before it, that neighbour's `next` becomes the order's `next`. If not, it is the
  head, so the level's `head` becomes the order's `next`.
- If it has one after it, that neighbour's `prev` becomes the order's `prev`. If not, it is the
  tail, so the level's `tail` becomes the order's `prev`.

Cancelling `b` changes `a.next` and `c.prev`. Cancelling `a` changes the level's `head` and
`b.prev` (to `nil`). Cancelling `c` changes `b.next` (to `nil`) and the level's `tail`. Cancelling
the only order sets both `head` and `tail` to `nil`, and the level is then empty.

### 7. When the last order at a price is cancelled, which two places must forget that price, and what breaks in `BestBid` if one is missed?

**My answer**

> idk answer these for me or help me decide

**Decision (made by Claude Code at my request)**

The side's `levels` map and its sorted `prices` slice.

- Missed in the slice: `BestBid` returns a price that has no orders, and matching then follows a
  level that is empty or missing and can dereference `nil`.
- Missed in the map: `BestBid` is still right, but the next order at that price finds the old
  level, so `levelAt` returns early and the price is never put back in the slice. The order rests
  at a price that `BestBid` cannot see.

`checkInvariants` catches both, because it requires the same number of levels and prices.

### 8. Should `Cancel` distinguish "never existed" from "already filled or cancelled"?

**My answer**

> idk answer these for me or help me decide

**Decision (made by Claude Code at my request)**

No. The book knows only what is resting. A filled or cancelled order leaves `b.orders`, so the
book cannot tell it from an ID it never saw, and remembering every ID ever would grow without
bound. `Cancel` returns one error, `ErrUnknownOrder`, meaning "not resting on this book".

The layer above keeps the order's history, so it can tell the cases apart: no record means
unknown, a filled order means too late to cancel, and an already cancelled order can be treated
as a repeated request that succeeds. Because the book forgets IDs, that layer must also reject
a reused order ID.
