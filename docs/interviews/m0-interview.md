# M0 interview: setup

My answers are recorded as I wrote them. Improved answers are written by Claude Code after review.

## Design questions before the build

### 1. Compose already runs Postgres. Why might the tests start their own with Testcontainers?

**My answer**

> You don't want the test to have the state that the Docker container has stored from Docker Compose.

**Improved answer**

Tests must not depend on data left in a long-lived database. Their own container also means they
run on a fresh machine or in CI without starting Compose first, with migrations applied from
scratch. Tests within one run can still share data (end-of-milestone
question 2).

### 2. If `docker compose up -d` exits successfully, what has that proved, and what has it not?

**My answer**

> It proves that the container was started, but it doesn't prove that the app works or Postgres can still be initialized or container can also crash

**Improved answer**

That the containers were started, not that the services are ready or stay up. Health checks with
`--wait` also prove each check passed at that moment. They do not prove the application can log in.

A check can mislead: on first boot the Postgres image runs a temporary server on the Unix socket,
so the health check here connects over TCP.

### 3. Flyway has applied `V1__init.sql`, and you then find a mistake in it. What happens if you edit the file, and what should you do instead?

**My answer**

> You should never edit the file, the validation finds a mismatch and it doesn't run afterwards. It fails. So instead you have to make a  V2

**Improved answer**

Leave it and add `V2`. Editing an applied migration changes its checksum, and Flyway refuses to
continue. `flyway repair` updates the recorded checksum without rerunning the SQL, so it can hide
a real schema difference.

A fresh test database would not notice the edit, so CI can stay green while a long-lived database
fails.

## End of milestone

### 1. The app refuses to start when Postgres is unreachable. When is that the right behaviour, and when could it hurt in production?

**My answer**

> when it's right: The database is a source of truth, and Flyway needs it at startup. So, a crash-loving instance is visible and never becomes ready, so no traffic reaches the have working service
> when it hurts: during a post-res failover or a full stack restart, every replica crash loops at once. A rolling deploy during a database blip can take all instances down. Recovery can produce a thundering herd

**Improved answer**

**Right:** the database is the source of truth and Flyway needs it at startup, so an instance
without it cannot do useful work. Failing makes the problem visible. In a Kubernetes rolling
update, new pods that never become ready stall the rollout while old pods keep serving.

**Hurts:** any replica that has to start while Postgres is unavailable, such as during a failover
or a full-stack restart, crash-loops. Crash-loop backoff can then delay recovery after the database
returns, and many instances may reconnect at once.

Instances already running do not rerun startup. A database blip takes them down only if something
else restarts them, typically a liveness probe that checks the database. A rollout can lose all
old pods if its settings allow that.

**Mitigations:** bounded startup retries (`spring.flyway.connect-retries`), backoff with jitter,
migrations as a separate job, and no database check in liveness.

This project has no readiness or liveness probes yet.

### 2. Two test classes extend `PostgresIntegrationTest`. How many Postgres containers start, and what does that mean for a test that counts rows?

**My answer**

> Only one container, Both subclasses share the same atSpringBootTest and @ IMport configuration. So Spring caches a single context and that context owns the single container  Bean
>
> A test that counts rows?
>
> You can create a second context and a second container by adding at ActiveProfile or at MockitoBean

**Improved answer**

**One.** Both classes have the same test configuration, so Spring caches one context, and the
container is a bean in that context. A change that alters the cache key, such as a different
`@ActiveProfiles` or a `@MockitoBean`, creates another context and another container.

**Rows carry over** between tests and classes, so an unqualified `count(*)` depends on what ran
earlier. Assert only on data the test created, for example under a unique account ID, or clean the
tables before each test.

`@Transactional` rollback is a poor fix for concurrency tests: it hides commit-time behaviour, and
other threads cannot see the uncommitted rows. Forcing a new context for isolation is slow and
does not isolate the tests that share that context.

### 3. The Postgres version appears in both Compose and the test configuration. What happens in CI if someone updates only one, and how would you catch it?

**My answer**

> CI runs `./gradew check` , which uses only the version in TestContainersConfiguration. A change made only to deploy/compose.yaml goes undetected, so local dev and CI silently diverge
>
> catch it by
> use single source of truth. either have a test parse the image from compose.yaml and compare it to the constant, or have the test configuration read it from there. optoinally add a ci job that runs against compose

**Improved answer**

CI has two jobs. `check` uses the version in `TestcontainersConfiguration`. `compose` runs
`docker compose up -d --wait` with the version in `deploy/compose.yaml`.

Each job uses its own version, so two valid but different versions can both pass, and local
development and tests silently diverge. The `compose` job catches an image that cannot be pulled
or never becomes healthy. The database test catches a different major version on the test side,
because it asserts 18, but not a different minor version.

**Fix:** have one source of truth. I would have the test configuration read the image from
`compose.yaml`. The alternative is a test that compares the two. Neither is implemented yet.
