# Idiom list

Running list of idiomatic Java and Go points, added as each roadmap phase lands (CLAUDE.md rule 7).
Format: **idiom** (what to do) / *avoid* (the habit it replaces) / where it showed up.

## Java

### M1 – Ledger
- **Records for immutable value types** (`Posting`, `AccountId`) / *avoid* getter/setter classes and hand-written `equals`.
- **Validate in the compact constructor** so an invalid value cannot exist (ADR 0002).
- **`BigDecimal.compareTo`/`isEqualByComparingTo`, never `equals`**: `2.0` and `2.00` are not `equals`.

### M2 – Orders
- **Enum owns its transition table, and `switch` expressions have no `default`** (`OrderStatus.allowedNext()`):
  adding a status fails to compile until every case is handled / *avoid* `if/else` chains and a `default` that hides new states.
- **`EnumSet` for sets of enum values** / *avoid* `HashSet<Enum>`.
- **Immutable domain object: a transition returns a new instance** (`Order.cancel()`) / *avoid* mutating setters; see ADR 0005.
- **Throw `IllegalStateException` for an illegal transition** (ADR 0002) / *avoid* returning boolean or null.
- **Generate IDs in the domain** (`OrderId` wrapping `UUID`) / *avoid* letting the DB assign them before the object exists.
- **`Objects.requireNonNull(x, "msg")` in the compact constructor** (`OrderId`, `Order`) / *avoid* `if (x == null) throw new NullPointerException(...)`.
- **Static factory on the id type (`OrderId.newId()`), the id passed *into* `Order.place`** so tests stay deterministic / *avoid* calling `UUID.randomUUID()` inside the domain object.
- **`static final SecureRandom` shared** (it is thread-safe) / *avoid* `new SecureRandom()` per call.
- **AssertJ `assertThatThrownBy(...).isInstanceOf(...)`; `usingRecursiveComparison().ignoringFields(...)`** / *avoid* `@Test(expected=...)`, `try/fail/catch`.

### M3 – Risk
_(to fill)_

### M4 – Executions
_(to fill)_

## Go

### M5-core – Matching engine
_(to fill as the code lands; candidates: small interfaces defined at the consumer, errors as values with `errors.Is/As`, table-driven tests with `t.Run`, `context` first parameter, no `init()` or global state, `-race` always)_

### M5 – Exchange service
_(to fill)_
