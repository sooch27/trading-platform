# Architecture

A retail/crypto brokerage: customers place orders, the broker checks risk, routes to an
exchange, records fills, and keeps money and positions correct.

**Guiding principle:** money and order state live in Java with strong transactional
guarantees. The latency-sensitive, highly concurrent parts (matching, market data) live in
Go. Kafka with protobuf schemas is the contract between them. Kafka is never inside the
matching loop; it sits around it for durability, fan-out and integration.

```
client ─REST─► Order Service (Java) ─► Risk checks ─► orders.commands (Kafka, key=symbol)
                    │                                        │
              Postgres: orders, ledger,              Exchange (Go): per-symbol order books
              positions, outbox                       ├─► executions (Kafka)
                    ▲                                 └─► marketdata.l2 (Kafka)
                    └── Execution consumer (Java): fills → ledger + positions
Market Data Gateway (Go): Coinbase/Kraken public feeds → conflation → WebSocket fan-out
Load/Chaos Bots (Go): market makers, takers, burst traders, bad actors
Reconciliation (Java): orders vs executions vs ledger vs positions
```

## Repository layout
```
order-service/   Java: API, orders, risk, ledger, positions, execution consumer, reconciliation
exchange/        Go: matching engine
marketdata/      Go: feed adapters, hub, WebSocket gateway
bots/            Go: load and chaos traders
contracts/       protobuf schemas (shared by both languages)
deploy/          Compose, Helm, Terraform, Chaos Mesh experiments
docs/            ARCHITECTURE, ROADMAP, adr/, postmortems/
```

## Order Service (Java)

### API
| Method | Path | Notes |
|---|---|---|
| POST | `/v1/orders` | `Idempotency-Key` header required |
| POST | `/v1/orders/{id}/cancel` | Idempotent |
| GET | `/v1/orders/{id}` | |
| GET | `/v1/accounts/{id}/positions` | |
| GET | `/v1/accounts/{id}/balances` | Derived from ledger postings |

Order types: LIMIT, MARKET. Time in force: GTC, IOC.

### Order state machine
```
NEW → RISK_CHECKED → SENT → ACKED → PARTIALLY_FILLED → FILLED
 │         │                  │            │
 └→ REJECTED                  └→ CANCEL_REQUESTED → CANCELED
                              └→ EXPIRED (IOC remainder)
```
Illegal transitions throw. Every transition is persisted and emits an event via the outbox.

### Pre-trade risk
- Buying power = available cash minus open-order holds
- Max order notional per account
- Per-symbol position limit
- Price collar: reject limit prices more than X% from the last trade price
- Velocity limit: orders per second per account (Redis)

### Ledger (double-entry, append-only)
- Accounts per customer and asset: `available`, `held`; system accounts: `fees`, `exchange_clearing`
- Every journal entry balances per asset or it is rejected
- Place a buy: cash `available → held`. Place a sell: asset `available → held`.
- Fill: `held → exchange_clearing`, asset/cash in from `exchange_clearing`, fee to `fees`
- Cancel/reject/expire: release the remaining hold `held → available`
- Balances are derived (sum of postings, or snapshot + later postings), never updated in place

### Exactly-once effects
1. **Idempotent API:** unique `(account_id, idempotency_key)`. Same key + different payload = 422.
2. **One transaction:** order state + ledger entry + outbox row commit together.
3. **Outbox:** a publisher sends outbox rows to Kafka (at-least-once).
4. **Idempotent consumers:** the execution consumer dedupes on `execution_id` (unique constraint).

### Kafka topics
| Topic | Key | Producer → Consumer |
|---|---|---|
| `orders.commands` | symbol | Order Service → Exchange |
| `executions` | symbol | Exchange → Order Service |
| `marketdata.l2` | symbol | Exchange → Gateway |
| `orders.events` | accountId | Order Service → audit, notifications |
| `*.retry`, `*.dlq` | same as source | Retry with backoff, then dead-letter queue; replay tool |

### Reconciliation (scheduled)
- Every execution maps to exactly one ledger entry
- Every journal entry balances
- Positions = sum of fills per account and symbol
- No open hold on an order in a terminal state
- Mismatches → metric + alert + report row; never auto-fixed silently

## Exchange (Go)
- One goroutine per symbol owns its order book; commands arrive over a channel. No locks in the hot path.
- Price-time priority; LIMIT, MARKET, IOC; cancel
- Prices and quantities are int64 ticks and lots
- Deterministic: same command sequence → same book and executions
- Recovery: periodic snapshot (book + Kafka offset); on restart, load the snapshot and replay from the offset
- Benchmark: goroutine-per-book vs a single global mutex, 1–16 cores

## Market Data Gateway (Go)
- `Feed` interface: `Run(ctx, out chan<- Event) error`, with Coinbase, Kraken and simulator adapters
- Adapters only normalize; venue quirks stay inside them. One channel per feed so a burst on one can't delay another.
- Hub with a size-1 conflating mailbox per symbol (keep latest, drop stale)
- WebSocket fan-out with a bounded channel per client; slow clients are dropped or downsampled
- Benchmark: p99 staleness under 10× bursts, naive queue vs conflation

## Bots (Go)
1,000+ goroutine traders: market makers, takers, burst traders, bad actors (duplicate
idempotency keys, oversized orders, cancel storms). Seeded randomness for reproducible runs.

## Invariants (checked by tests, reconciliation and chaos experiments)
1. No lost and no duplicated fills
2. Every journal entry balances; total of each asset is conserved
3. Positions equal the sum of fills
4. Every hold is eventually settled or released
5. Replaying the exchange from snapshot + offset reproduces identical state

## Observability
- OpenTelemetry traces across Java and Go (trace ID carried in Kafka headers)
- Metrics: order-to-ack latency (p50/p99/p999), consumer lag, DLQ depth, conflation count,
  staleness, reconciliation mismatches
- Structured JSON logs with order ID and trace ID

## Security
- Authenticated API (JWT); account ownership checked on every request
- Input validation at the edge; reject unknown symbols and non-positive quantities
- Secrets come from the environment / Kubernetes secrets, never from the repo
- CI: SpotBugs, gosec, Trivy image scan, dependency scanning
