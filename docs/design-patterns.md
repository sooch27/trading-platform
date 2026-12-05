# Design patterns

The patterns this project uses or has decided to use, and why. Add an entry when a pattern
is introduced in code, and link the ADR if there is one. "Planned" entries come from
[ARCHITECTURE.md](ARCHITECTURE.md) and [ROADMAP.md](ROADMAP.md); change their status when the
code exists.

| Pattern | Where | Status |
|---|---|---|
| Hexagonal architecture (ports and adapters) | Java `order-service` | In use (package layout) |
| Shared test fixture via cached Spring context | `PostgresIntegrationTest` | In use |
| Value object | `Money`, `Asset`, account identifiers | Planned (M1) |
| Validating constructor / always-valid object | Ledger domain, [ADR 0002](adr/0002-domain-validation-and-error-handling.md) | Planned (M1) |
| State machine | Order lifecycle | Planned (M2) |
| Transactional outbox | Order service to Kafka | Planned (M2) |
| Idempotent receiver | API and execution consumer | Planned (M2, M4) |
| Adapter (feed normalisation) | Go market data `Feed` implementations | Planned (M5+) |
| Conflation (latest-value mailbox) | Go market data hub | Planned |

## Hexagonal architecture (ports and adapters)

- **What:** the `domain` package holds the rules and has no Spring imports. `application`
  coordinates use cases and declares the ports it needs (for example a ledger repository
  interface). `adapters` implements those ports (JDBC, Kafka, REST).
- **Why:** the ledger and order rules are the valuable part, and they can be unit tested
  with plain JUnit and no database. Infrastructure can change without touching them.
- **Tradeoff:** more types and mapping code than calling Spring Data from a controller.
  The cost is worth it only where rules are non-trivial, so keep trivial CRUD simple.
- **Rule:** dependencies point inward. `domain` imports nothing from `application` or
  `adapters`.

## Adapter

- **What:** a class that converts one interface into the one the caller expects. In the
  Java service, an adapter implements a port (for example a JDBC-backed ledger
  repository). In the Go gateway, each venue (Coinbase, Kraken, simulator) implements
  one `Feed` interface and normalises its own quirks.
- **Why:** venue and infrastructure details stay inside the adapter, and the rest of the
  code sees one shape.
- **Tradeoff:** a mapping layer to maintain. Keep adapters thin, with no business rules.

## Value object

- **What:** a small immutable type compared by value, such as an amount with its asset.
  It carries its own rules (for example the number of decimals an asset allows) so that
  no caller has to remember them.
- **Why:** avoids passing bare `BigDecimal` and strings around, and removes a class of
  mix-ups such as adding USD to BTC.
- **Java form:** a `record` with a validating compact constructor.

## Validating constructor (always-valid object)

- **What:** an instance cannot be created in an invalid state. Rules are checked in the
  constructor and failures throw.
- **Why:** code that holds a `JournalEntry` never re-checks it. See
  [ADR 0002](adr/0002-domain-validation-and-error-handling.md) for the alternatives we
  rejected.
- **Tradeoff:** validation failures are exceptions, so callers that handle untrusted
  input must validate first.

## State machine

- **What:** order status changes only along allowed transitions; an illegal transition
  throws. Each transition is persisted and emits an event.
- **Why:** makes illegal order states unrepresentable and gives one place to audit.

## Transactional outbox

- **What:** the event is written in the same database transaction as the state change,
  and a separate publisher sends it to Kafka.
- **Why:** avoids the dual-write problem (state saved, event lost, or the reverse).
- **Tradeoff:** delivery is at-least-once, so consumers must be idempotent.

## Idempotent receiver

- **What:** repeating a request or message has the same effect as processing it once,
  enforced by unique constraints (API idempotency key, `execution_id`). Redis is only a
  fast path.
- **Why:** retries and redelivery are normal in HTTP and Kafka.

## Shared test fixture via cached Spring context

- **What:** tests that extend `PostgresIntegrationTest` share one Spring context, and so
  one Postgres container.
- **Tradeoff:** fast, but the database is not reset between tests. Each test must create
  and assert on its own data (unique IDs) and never assume an empty table.
