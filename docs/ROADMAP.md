# Roadmap

Work one milestone at a time. Don't start the next until the current one meets the
definition of done. Mark the current milestone below.

**Current milestone:** M1 (ledger)

**Order of work:** M1 → M4 (Java), with M5-core (Go) running alongside on its own branch, then
the rest of M5 (Kafka, protobuf, snapshots) to connect the two, then M6 onward. A Java and
distributed systems refresher is still the priority. The one-milestone-at-a-time rule applies
within each track.

## Definition of done (every milestone)
- [ ] Tests green, output shown, including at least one concurrency or failure test
- [ ] I can explain every line I wrote
- [ ] ADR written for significant decisions (`docs/adr/NNNN-title.md`)
- [ ] README updated: what it does, how to run it
- [ ] `AI-USAGE.md` updated
- [ ] 3 interview questions answered and graded

---

## M0 – Setup
Claude may generate most of this.
- Monorepo layout (see ARCHITECTURE.md)
- Gradle (Kotlin DSL) project for `order-service`, Java 21, Spring Boot 3
- Docker Compose: Postgres, Redpanda, Redis
- Testcontainers base integration test that starts Postgres
- GitHub Actions: `./gradlew check`
- Empty `docs/adr/`, `AI-USAGE.md`, README skeleton

**Done when:** `docker compose up -d` and `./gradlew check` both pass, locally and in CI.

## M1 – Ledger (Java)
- Accounts, postings, balanced journal entries (reject unbalanced)
- Holds and releases
- Derived balance queries
- Property test (jqwik): every generated entry balances; asset totals are conserved
- Concurrency test: many threads posting to the same account give the correct final balance

**Interview angle:** why append-only, why double-entry, why `BigDecimal`, how you'd scale balance reads.

## M2 – Orders API, idempotency, outbox (Java)
- Order domain + state machine (illegal transitions throw)
- `POST /v1/orders` and cancel, with `Idempotency-Key`
- Order + ledger hold + outbox row in ONE transaction
- Outbox publisher → Kafka (`orders.commands`, `orders.events`)
- Tests: duplicate request returns the same order; same key + different payload → 422;
  crash between commit and publish still publishes exactly once (at-least-once + dedupe)

**Interview angle:** the dual-write problem, why outbox, exactly-once vs at-least-once.

## M3 – Pre-trade risk (Java)
- Buying power, max notional, position limit, price collar, velocity limit (Redis)
- Stub exchange (in Java or a simple consumer) that acks and fills, so the flow works end to end

**Interview angle:** where risk checks live, race between two concurrent orders spending the same cash.

## M4 – Executions, positions, reconciliation (Java)
- Idempotent execution consumer (dedupe on `execution_id`)
- Partial fills, ledger settlement, fees, positions
- Retry topics + DLQ + replay tool
- Reconciliation job checking the invariants in ARCHITECTURE.md

**Milestone result:** the Java core is a complete project on its own. Safe stopping point.

## M5-core – Standalone Go matching engine
No Kafka, no protobuf, no Docker, no Java. Just Go and its standard library.
- Go module in `exchange/`; Go basics as needed (modules, testing, goroutines, channels)
- Order book: price levels with FIFO queues, price-time priority; int64 ticks and lots
- LIMIT, MARKET, IOC; cancel; partial fills; execution reports
- Table-driven tests for every order type and edge case (empty book, crossing many levels,
  self-cancel, cancel of a filled order)
- Engine: one goroutine per symbol owning its book; commands and results over channels;
  graceful shutdown with `context`
- Baseline: same engine behind one global `sync.Mutex`
- Benchmarks at `-cpu=1,2,4,8,16`, `-benchmem`; pprof CPU profile + flame graph
- `go test -race ./...` clean; one fuzz test (`go test -fuzz`) asserting the book never crosses
  and quantity is conserved
- README section: design, how to run, real benchmark numbers and chart

**Done when:** all of the above passes, and I can explain why the goroutine version scales.

## M5 – Go exchange (connect to the platform)
- Protobuf contracts in `contracts/`, buf lint + breaking-change check in CI
- Per-symbol goroutine order books; price-time priority; LIMIT/MARKET/IOC; cancel
- Consume `orders.commands`, produce `executions` + `marketdata.l2`
- Snapshot + replay recovery; determinism test
- Fuzz test the matching engine (`go test -fuzz`)
- Benchmark goroutine-per-book vs single mutex across cores; flame graph with pprof
- Replace the stub exchange

**Interview angle:** single-writer principle, why no locks, how replay guarantees recovery.

## M6 – Go market data gateway
- `Feed` interface; Coinbase/Kraken + simulator adapters; contract tests for every adapter
- Hub with per-feed channels, conflating mailboxes, WebSocket fan-out, slow-consumer handling
- Staleness benchmark: naive queue vs conflation under 10× bursts
- Order Service uses last trade price for the price collar

## M7 – Go bots + load testing
- Goroutine traders: market makers, takers, burst, bad actors; seeded
- Measure end-to-end throughput and p99 order-to-ack latency; record results in the README

## M8 – Production
- kind + Helm charts for every service; Istio mTLS + retries/timeouts
- OpenTelemetry tracing across Java and Go; Grafana dashboards
- CI quality gates: race detector, SpotBugs, gosec, Trivy, buf, benchmark regression
- Optional: short-lived EKS demo via Terraform (tear down afterwards)

## M9 – Chaos + postmortem
- Chaos Mesh experiments: kill the exchange mid-stream, partition Kafka, slow Postgres,
  duplicate deliveries, consumer crash during a fill
- After each: run the invariant checks; record hypothesis, result, fix
- Write one full postmortem in `docs/postmortems/`

## M10 – Portfolio polish
- README: one-paragraph pitch, architecture diagram, "why these choices", benchmark charts,
  one-command run, ADR index
- 2-minute demo video script
- Resume bullets with real numbers from M5–M7
