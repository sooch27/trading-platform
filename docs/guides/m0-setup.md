# M0 setup, step by step

This rebuilds the M0 state of this repository from an empty folder: a Java 21 and Spring Boot
4.1.3 service, Postgres, Redpanda and Redis in Docker Compose, tests against a real Postgres,
and CI on GitHub Actions.

Commands assume macOS (Apple silicon) with zsh or bash. Run them from the project root unless a
step says otherwise. Each step ends with what you should see. **If you see something else, stop
and fix it before going on.**

## Words used here

| Word | Meaning |
|---|---|
| Gradle wrapper (`./gradlew`) | A script in the repo that downloads and runs the right Gradle version, so nobody installs Gradle |
| Spring Initializr | The service at start.spring.io that generates an empty Spring project |
| Docker Compose | Runs several containers described in one YAML file |
| Health check | A command Docker repeats inside a container to decide whether the service is ready |
| Testcontainers | A library that starts throwaway containers from inside tests |
| Flyway | Applies numbered SQL files to a database, once each, in order |
| CI | A server that runs your checks on every push |

## 0. Tools

Check what you have:

```sh
uname -m
java -version
/usr/libexec/java_home -V
docker version
docker compose version
git --version
gh --version
gh auth status
```

This was built with JDK 21.0.4, Docker 29 with Docker Desktop, Compose v5.1.1, git 2.44.0 and
gh 2.30.0 on `arm64`. Gradle does not need to be installed. Go is not needed until M5.

If something is missing, these are the usual Homebrew installs. They were **not run** while
building this project, because the tools were already there:

```sh
brew install --cask temurin@21
brew install --cask docker-desktop
brew install git gh
gh auth login
```

Start Docker Desktop and wait until `docker info` succeeds.

Having several JDKs is fine. The build asks for Java 21 itself (step 4).

## 1. Create the folder

```sh
mkdir trading-platform
cd trading-platform
git init -b main
```

## 2. Directory layout

Git does not track empty folders, so each placeholder gets an empty `.gitkeep` file.

<!-- run -->
```sh
base=order-service/src/main/java/com/trading/orderservice
mkdir -p $base/domain $base/application $base/adapters
mkdir -p order-service/src/main/resources order-service/src/test/java/com/trading/orderservice
mkdir -p exchange marketdata bots contracts deploy docs/adr docs/postmortems .github/workflows
touch exchange/.gitkeep marketdata/.gitkeep bots/.gitkeep contracts/.gitkeep docs/adr/.gitkeep docs/postmortems/.gitkeep
```

## 3. Get the Gradle wrapper

Generate a skeleton with Spring Initializr and keep only the wrapper files. The rest is written
by hand in the next steps.

<!-- run -->
```sh
tmp=$(mktemp -d)
curl -sf https://start.spring.io/starter.zip \
  -d type=gradle-project-kotlin -d language=java -d bootVersion=4.1.3 -d javaVersion=21 \
  -d groupId=com.trading -d artifactId=order-service -d name=order-service \
  -d packageName=com.trading.orderservice \
  -d dependencies=web,jdbc,flyway,postgresql,testcontainers \
  -o "$tmp/skeleton.zip"
unzip -q "$tmp/skeleton.zip" -d "$tmp/skeleton"
mkdir -p gradle/wrapper
cp "$tmp/skeleton/gradlew" "$tmp/skeleton/gradlew.bat" "$tmp/skeleton/.gitattributes" .
cp "$tmp/skeleton/gradle/wrapper/gradle-wrapper.jar" "$tmp/skeleton/gradle/wrapper/gradle-wrapper.properties" gradle/wrapper/
chmod +x gradlew
```

The wrapper used Gradle 9.9.3. Initializr only offers current versions: if it rejects 4.1.3
later on, generate with a version it does offer. Only the wrapper is taken from the zip, and the
build file below still pins 4.1.3.

## 4. Build files and application

The root build lists one module. More will be added later.

<!-- file: settings.gradle.kts -->
**`settings.gradle.kts`**

```kotlin
rootProject.name = "trading-platform"

include("order-service")
```

Things to notice in the module's build file:

- `toolchain` makes Gradle compile and test with Java 21, whatever your default JDK is.
- Spring Boot's plugin decides most library versions, so dependencies have no version numbers.
- Kafka and Redis libraries are left out until a milestone uses them.
- `testLogging` prints each test result, so you can see what ran.

<!-- file: order-service/build.gradle.kts -->
**`order-service/build.gradle.kts`**

```kotlin
import org.gradle.api.tasks.testing.logging.TestExceptionFormat

plugins {
    java
    id("org.springframework.boot") version "4.1.3"
    id("io.spring.dependency-management") version "1.1.7"
}

group = "com.trading"
version = "0.0.1-SNAPSHOT"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("org.springframework.boot:spring-boot-starter-jdbc")
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.flywaydb:flyway-database-postgresql")
    runtimeOnly("org.postgresql:postgresql")

    testImplementation("org.springframework.boot:spring-boot-starter-flyway-test")
    testImplementation("org.springframework.boot:spring-boot-starter-jdbc-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    testLogging {
        events("passed", "skipped", "failed")
        exceptionFormat = TestExceptionFormat.FULL
    }
}
```

<!-- file: .gitignore -->
**`.gitignore`**

```
# Gradle
.gradle/
build/
!gradle/wrapper/gradle-wrapper.jar

# IDEs and OS
.idea/
*.iml
.vscode/
.DS_Store

# Local environment and secrets
.env
.env.*
!.env.example
```

<!-- file: order-service/src/main/java/com/trading/orderservice/OrderServiceApplication.java -->
**`order-service/src/main/java/com/trading/orderservice/OrderServiceApplication.java`**

```java
package com.trading.orderservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class OrderServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(OrderServiceApplication.class, args);
	}

}
```

<!-- file: order-service/src/main/resources/application.properties -->
**`order-service/src/main/resources/application.properties`**

```properties
spring.application.name=order-service
```

The three packages are the hexagonal layout. `domain` holds business rules and must not import
Spring. `application` holds use cases. `adapters` talks to HTTP, Postgres and Kafka. Nothing
enforces this yet.

<!-- file: order-service/src/main/java/com/trading/orderservice/domain/package-info.java -->
**`order-service/src/main/java/com/trading/orderservice/domain/package-info.java`**

```java
/**
 * Business rules: entities, value objects and invariants. No Spring imports.
 */
package com.trading.orderservice.domain;
```

<!-- file: order-service/src/main/java/com/trading/orderservice/application/package-info.java -->
**`order-service/src/main/java/com/trading/orderservice/application/package-info.java`**

```java
/**
 * Use cases and the ports they depend on. Owns transaction boundaries.
 */
package com.trading.orderservice.application;
```

<!-- file: order-service/src/main/java/com/trading/orderservice/adapters/package-info.java -->
**`order-service/src/main/java/com/trading/orderservice/adapters/package-info.java`**

```java
/**
 * Everything that talks to the outside world: HTTP, Postgres, Kafka, Redis.
 */
package com.trading.orderservice.adapters;
```

## 5. Red: a test that needs a database

Write the test first. There is no database configured yet, so it must fail.

<!-- file: order-service/src/test/java/com/trading/orderservice/DatabaseIntegrationTest.java -->
**`order-service/src/test/java/com/trading/orderservice/DatabaseIntegrationTest.java`**

```java
package com.trading.orderservice;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

@SpringBootTest
class DatabaseIntegrationTest {

    @Autowired
    JdbcClient jdbc;

    @Test
    void applicationQueriesPostgres18() {
        int versionNumber = jdbc.sql("SELECT current_setting('server_version_num')::int")
                .query(Integer.class)
                .single();

        assertThat(versionNumber / 10_000).isEqualTo(18);
    }
}
```

<!-- run: fail -->
```sh
./gradlew check
```

Expect `BUILD FAILED`, with this near the bottom of the error chain:
`Failed to determine a suitable driver class`. In plain words: the app was told to use a database
and given no address for one.

## 6. Green: give the test a real Postgres

`@ServiceConnection` tells Spring to take the database address and password from the container,
so nothing is configured by hand. The image tag is exact, never `latest`.

<!-- file: order-service/src/test/java/com/trading/orderservice/TestcontainersConfiguration.java -->
**`order-service/src/test/java/com/trading/orderservice/TestcontainersConfiguration.java`**

```java
package com.trading.orderservice;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

@TestConfiguration(proxyBeanMethods = false)
class TestcontainersConfiguration {

    /** Keep in step with the postgres image in deploy/compose.yaml. */
    private static final String POSTGRES_IMAGE = "postgres:18.7-alpine";

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres() {
        return new PostgreSQLContainer(POSTGRES_IMAGE);
    }
}
```

A base class keeps that wiring in one place. Read its comment: data is **not** reset between tests.

<!-- file: order-service/src/test/java/com/trading/orderservice/PostgresIntegrationTest.java -->
**`order-service/src/test/java/com/trading/orderservice/PostgresIntegrationTest.java`**

```java
package com.trading.orderservice;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Base class for tests that need a real Postgres.
 *
 * <p>Subclasses with the same configuration share one cached Spring context, and so one
 * container. The database is NOT reset between tests: each test must create the data it
 * needs and must not assume the tables are empty.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
public abstract class PostgresIntegrationTest {
}
```

Now replace the test so it extends the base class:

<!-- file: order-service/src/test/java/com/trading/orderservice/DatabaseIntegrationTest.java -->
**`order-service/src/test/java/com/trading/orderservice/DatabaseIntegrationTest.java`**

```java
package com.trading.orderservice;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

class DatabaseIntegrationTest extends PostgresIntegrationTest {

    @Autowired
    JdbcClient jdbc;

    @Test
    void applicationQueriesPostgres18() {
        int versionNumber = jdbc.sql("SELECT current_setting('server_version_num')::int")
                .query(Integer.class)
                .single();

        assertThat(versionNumber / 10_000).isEqualTo(18);
    }
}
```

<!-- run -->
```sh
./gradlew check
```

Expect `applicationQueriesPostgres18() PASSED` and `BUILD SUCCESSFUL`. A warning that says
`No migrations found` is normal until M1.

## 7. A failure test

The app should refuse to start if it cannot reach its database.

<!-- file: order-service/src/test/java/com/trading/orderservice/DatabaseUnavailableStartupTest.java -->
**`order-service/src/test/java/com/trading/orderservice/DatabaseUnavailableStartupTest.java`**

```java
package com.trading.orderservice;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.ConnectException;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;

class DatabaseUnavailableStartupTest {

    @Test
    void applicationRefusesToStartWhenDatabaseIsUnreachable() {
        var application = new SpringApplicationBuilder(OrderServiceApplication.class)
                .web(WebApplicationType.NONE);

        // Port 1 on loopback: nothing listens there, so the connection is refused.
        assertThatThrownBy(() -> application
                        .run(
                                "--spring.datasource.url=jdbc:postgresql://127.0.0.1:1/trading",
                                "--spring.datasource.username=nobody",
                                "--spring.datasource.password=nothing")
                        .close())
                .hasRootCauseInstanceOf(ConnectException.class);
    }
}
```

<!-- run -->
```sh
./gradlew check
```

Expect both tests to pass.

This test passed the first time, so it has not yet shown it can catch anything. Prove it can.
Temporarily add a fourth argument to `run(...)`:

```java
"--spring.datasource.password=nothing",
"--spring.flyway.enabled=false")
```

<!-- verify: mutate -->
Run `./gradlew check` again. Expect this test to **fail** with
`Expecting code to raise a throwable`. Then remove the line and run it once more to see it pass.

Why: Flyway connects to the database during startup. Without it, the connection pool waits until
the first query, so the app would start happily with no database.

## 8. Local infrastructure with Compose

- Host ports are bound to `127.0.0.1`, so other machines cannot reach them.
- Postgres is on **5433**, because a locally installed Postgres usually holds 5432.
- The Postgres health check uses TCP on purpose (see the comment in the file).
- `trading` is a development-only password.

<!-- file: deploy/compose.yaml -->
**`deploy/compose.yaml`**

```yaml
# Local development infrastructure. The passwords are dev-only defaults; ports are
# bound to loopback so nothing is reachable from the network.
services:
  postgres:
    # Keep in step with TestcontainersConfiguration.
    image: postgres:18.7-alpine
    environment:
      POSTGRES_DB: trading
      POSTGRES_USER: trading
      POSTGRES_PASSWORD: ${POSTGRES_PASSWORD:-trading}
    ports:
      # 5433 on the host, so it doesn't collide with a locally installed Postgres.
      - "127.0.0.1:${POSTGRES_PORT:-5433}:5432"
    volumes:
      - postgres-data:/var/lib/postgresql
    healthcheck:
      # TCP on purpose: the temporary server used during first-time init listens only
      # on the Unix socket and would otherwise report ready too early.
      test: ["CMD", "pg_isready", "-h", "127.0.0.1", "-U", "trading", "-d", "trading"]
      interval: 2s
      timeout: 3s
      retries: 30

  redpanda:
    image: redpandadata/redpanda:v26.2.8
    command:
      - redpanda
      - start
      - --mode=dev-container
      - --smp=1
      # Containers connect to redpanda:9092; processes on the host use 127.0.0.1:19092.
      - --kafka-addr=internal://0.0.0.0:9092,external://0.0.0.0:19092
      - --advertise-kafka-addr=internal://redpanda:9092,external://127.0.0.1:19092
    ports:
      - "127.0.0.1:19092:19092"
    volumes:
      - redpanda-data:/var/lib/redpanda/data
    healthcheck:
      test: ["CMD-SHELL", "rpk cluster health | grep -qE 'Healthy:.+true'"]
      interval: 3s
      timeout: 5s
      retries: 30

  redis:
    image: redis:8.10.3-alpine
    ports:
      - "127.0.0.1:6379:6379"
    healthcheck:
      test: ["CMD", "redis-cli", "ping"]
      interval: 2s
      timeout: 3s
      retries: 30

volumes:
  postgres-data:
  redpanda-data:
```

<!-- file: compose.yaml -->
**`compose.yaml`**

```yaml
# Lets `docker compose up -d` work from the repo root. Services live in deploy/.
name: trading-platform
include:
  - deploy/compose.yaml
```

<!-- run -->
```sh
docker compose up -d --wait
docker compose ps
docker compose exec -T redis redis-cli ping
docker compose exec -T redpanda rpk cluster health
```

Expect three services marked `healthy`, then `PONG`, then `Healthy: true`.

`--wait` matters: plain `up -d` returns once containers have started, not once they are ready.

## 9. Run the app against Compose

A Spring *profile* is a named set of settings. Only the `local` profile knows the Compose address.

<!-- file: order-service/src/main/resources/application-local.properties -->
**`order-service/src/main/resources/application-local.properties`**

```properties
# Points at the Compose stack. Activate with: --spring.profiles.active=local
# Without this profile, the datasource must come from the environment.
spring.datasource.url=jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5433}/trading
spring.datasource.username=trading
spring.datasource.password=${POSTGRES_PASSWORD:trading}
```

<!-- run: server -->
```sh
./gradlew :order-service:bootRun --args='--spring.profiles.active=local'
```

Expect `Database: jdbc:postgresql://127.0.0.1:5433/trading (PostgreSQL 18.x)` and then
`Started OrderServiceApplication`. The command keeps running; stop it with Ctrl+C.

Then stop the containers. This keeps the data; adding `-v` deletes it.

<!-- run -->
```sh
docker compose down
```

## 10. Continuous integration

Two jobs: one runs the tests, one proves the Compose stack becomes healthy.
`cache-provider: basic` selects the open-source cache in the Gradle action.

<!-- file: .github/workflows/ci.yml -->
**`.github/workflows/ci.yml`**

```yaml
name: CI

on:
  push:
    branches: [main]
  pull_request:

permissions:
  contents: read

jobs:
  check:
    runs-on: ubuntu-latest
    timeout-minutes: 15
    steps:
      - uses: actions/checkout@v7
      - uses: actions/setup-java@v6
        with:
          distribution: temurin
          java-version: "21"
      - uses: gradle/actions/setup-gradle@v6
        with:
          cache-provider: basic
      - run: ./gradlew check --console=plain

  compose:
    runs-on: ubuntu-latest
    timeout-minutes: 10
    steps:
      - uses: actions/checkout@v7
      - run: docker compose up -d --wait --wait-timeout 180
      - if: failure()
        run: docker compose logs
```

## 11. README and AI usage log

The README refers to `assets/icon.svg`, a placeholder icon that was already in the original
repository. Delete that first line if you do not have it.

<!-- file: README.md -->
**`README.md`**

````markdown
<img src="assets/icon.svg" width="64" height="64" alt="">

# trading-platform

A brokerage trading platform built as a learning and portfolio project: order management and a
double-entry ledger in Java, an exchange and market data gateway in Go, Kafka between them.

**Status:** M0 (setup). There is no trading functionality yet. See [the roadmap](docs/ROADMAP.md).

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
````

<!-- file: AI-USAGE.md -->
**`AI-USAGE.md`**

```markdown
# AI usage

How AI assistance is used in this project. The rules are in [CLAUDE.md](CLAUDE.md): I write the
core logic; the assistant mentors, reviews, and may generate scaffolding.

| Milestone | Generated by Claude Code | Written by me |
|---|---|---|
| M0 | Gradle build and wrapper, Spring Boot application class, empty package structure, integration test base class and two tests, Compose files, `local` profile, GitHub Actions workflow, `.gitignore`, README, this file, the [setup guide](docs/guides/m0-setup.md) | |
```

## 12. Push and check CI

Look at the list before committing. No passwords, `.env` files or build output should be in it.

```sh
git add -A
git status
git commit -m "M0: project skeleton, local stack and CI"
```

For a new repository (**not run** here, because the repository already existed):

```sh
gh repo create trading-platform --private --source=. --push
```

For an existing repository, which is what happened here, connect to it **before** your first
commit, so your work goes on top of what is there:

```sh
git remote add origin https://github.com/<your-user>/trading-platform.git
git pull origin main
# now add, commit, then:
git push -u origin main
```

Then watch the run:

```sh
gh run list -L 1
gh run watch <run-id> --exit-status
```

Expect both `check` and `compose` to succeed.

## What each file does

Gradle builds and tests, Spring runs the app, Compose provides local services, and GitHub
Actions checks each change.

| File | What it does |
|---|---|
| `settings.gradle.kts` | Names the project and lists its modules |
| `order-service/build.gradle.kts` | Sets Java 21, libraries and test behaviour |
| `gradlew`, `gradlew.bat` | Run Gradle on macOS/Linux or Windows without installing it |
| `gradle/wrapper/` (`.jar`, `.properties`) | Download the Gradle version the project specifies |
| `OrderServiceApplication.java` | The `main` method that starts Spring |
| `application.properties` | Settings that always apply; currently the app name |
| `application-local.properties` | Compose database login, used only with the `local` profile |
| `package-info.java` (three) | Describe `domain`, `application` and `adapters`, and keep those folders in Git |
| `TestcontainersConfiguration.java` | Starts a temporary Postgres and connects Spring to it |
| `PostgresIntegrationTest.java` | Base class so database tests share that setup |
| `DatabaseIntegrationTest.java` | Checks the app can query Postgres 18 |
| `DatabaseUnavailableStartupTest.java` | Checks the app will not start without a database |
| `deploy/compose.yaml` | Defines Postgres, Redpanda and Redis |
| `compose.yaml` | Includes that file, so Compose works from the root |
| `.github/workflows/ci.yml` | Runs the tests and starts the Compose stack |
| `.gitignore` | Keeps build output, editor files and secrets out of Git |
| `.gitattributes` | Keeps script line endings correct and treats `.jar` files as binary |
| `.gitkeep` | Lets Git keep an otherwise empty folder |

## Done when

- [ ] `./gradlew check` passes with two tests
- [ ] `docker compose up -d --wait` reports three healthy services
- [ ] Both CI jobs pass
- [ ] You can explain every file above

## When something goes wrong

| Symptom | Cause and fix |
|---|---|
| `Cannot connect to the Docker daemon` | Docker Desktop is not running. Start it. |
| `port is already allocated` | Another program holds the port. Find it with `lsof -nP -iTCP:5433 -sTCP:LISTEN`. For Postgres you can set `POSTGRES_PORT=5434`. |
| `docker compose up` sits on `Pulling` for minutes | Check `ps aux \| grep docker-credential`. See below. |
| `Failed to determine a suitable driver class` when running the app | You left out `--spring.profiles.active=local`. |
| `unknown flag: --commit` from `gh run list` | Your `gh` is old. Use `gh run list -L 1`. |

**Stuck image downloads.** Here, Docker's credential helper hung for ten minutes. The cause was
not confirmed; a macOS Keychain prompt or an old Docker Hub login are likely. First look for a
prompt, or run `docker logout` and `docker login`. These images are public, so they can also be
downloaded with an empty, temporary Docker config:

```sh
d=$(mktemp -d); echo '{}' > "$d/config.json"
for image in postgres:18.7-alpine redis:8.10.3-alpine redpandadata/redpanda:v26.2.8; do
  DOCKER_CONFIG="$d" DOCKER_HOST="unix://$HOME/.docker/run/docker.sock" docker pull "$image"
done
```

## How versions were chosen

Versions go out of date. Look them up again rather than copying these.

| What | Used | Where to look |
|---|---|---|
| Spring Boot | 4.1.3 (4.2.0 was out, but very new) | `https://repo1.maven.org/maven2/org/springframework/boot/spring-boot/maven-metadata.xml` |
| Postgres | 18.7 (19.0 was out, but very new) | Docker Hub tags for `postgres` |
| Redpanda | v26.2.8 (26.3.1 was out, but very new) | Docker Hub tags for `redpandadata/redpanda` |
| Redis | 8.10.3 | Docker Hub tags for `redis` |
| GitHub actions | `checkout@v7`, `setup-java@v6`, `setup-gradle@v6` | Each action's releases page |

## Appendix: what actually happened

The steps above are the clean path. This is the real order, including the wrong turns.

1. Read `CLAUDE.md`, the roadmap and the architecture doc. Checked installed tools.
2. A web search said Spring Boot 3.x open-source support had ended and 4.1 was newest. The
   second part was **wrong**: Maven Central showed 4.2.0, released on 19 November 2026. Check
   the package repository, not only search results.
3. Agreed the plan. Started on 4.1.3, the version that had been approved.
4. Found `trading-platform` already on GitHub, a placeholder made by the editor tool. Read its
   contents, then built on top of its commit without force-pushing.
5. Found Homebrew's `postgresql@15` on port 5432, so Compose uses 5433.
6. Red, green and failure tests, as in steps 5 to 7.
7. `docker compose up` hung in the credential helper. Downloaded the images anonymously.
8. Ran the app against Compose, pushed, and both CI jobs passed on 4.1.3.
9. Tried 4.2.0. Both tests passed, but nothing in the project needed it, so it was reverted
   before being committed. The project stays on 4.1.3.
