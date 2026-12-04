<img src="assets/icon.svg" width="64" height="64" alt="">

# trading-platform

A brokerage trading platform built as a learning and portfolio project: order management and a
double-entry ledger in Java, an exchange and market data gateway in Go, Kafka between them.

**Status:** the M0 setup (Java skeleton, local stack, CI) is in place. The current milestone is
M5-core, a standalone Go matching engine. There is no trading functionality yet. See
[the roadmap](docs/ROADMAP.md).

To rebuild this setup from scratch, follow the [M0 setup guide](docs/guides/m0-setup.md).

## Requirements

- JDK 21
- Docker with Compose

Gradle comes from the wrapper (`./gradlew`).

## Run

Start Postgres, Redpanda and Redis, and wait until they report healthy:

```sh
docker compose up -d --wait
```

| Service | Address on the host |
|---|---|
| Postgres | `127.0.0.1:5433` (database, user and dev password: `trading`) |
| Redpanda (Kafka API) | `127.0.0.1:19092` |
| Redis | `127.0.0.1:6379` |

Run the order service against that stack:

```sh
./gradlew :order-service:bootRun --args='--spring.profiles.active=local'
```

Stop the stack with `docker compose down`. Add `-v` to also delete its data.

## Test

```sh
./gradlew check
```

Needs Docker running, but not the Compose stack: integration tests start their own Postgres
with Testcontainers.

## Layout

| Path | Contents |
|---|---|
| `order-service/` | Java: `domain`, `application`, `adapters` |
| `exchange/`, `marketdata/`, `bots/` | Go components, from M5 |
| `contracts/` | Protobuf schemas, from M5 |
| `deploy/` | Compose now; Helm, Terraform and chaos experiments later |
| `docs/` | [Architecture](docs/ARCHITECTURE.md), [roadmap](docs/ROADMAP.md), ADRs, postmortems |
