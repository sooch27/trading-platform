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
