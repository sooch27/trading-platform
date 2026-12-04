# 0001. Java and Spring Boot versions

- Status: Accepted
- Date: 2026-12-04

## Context

`order-service` needs a fixed language and framework baseline before any domain code is
written. The build is Gradle (Kotlin DSL) and the test strategy relies on Testcontainers
and Spring Boot's `@ServiceConnection`, so the framework version affects test
infrastructure as well as production code.

Spring Boot 4.2.0 is available. It was tried against this project and works, but nothing
the project needs today depends on it.

## Decision

- **Java 21**, pinned through the Gradle toolchain (`languageVersion = JavaLanguageVersion.of(21)`),
  so the build does not depend on whichever JDK is on the developer's `PATH`.
- **Spring Boot 4.1.3**, pinned in `order-service/build.gradle.kts`.

We stay on 4.1.3 rather than 4.2.0. A newer version that happens to work is not a reason
to move: every upgrade costs a re-run of the test suite and a read of the release notes,
and at this stage it buys nothing.

## Consequences

- Java 21 features are available (records, sealed types, pattern matching for `switch`,
  virtual threads). Java-8-style code should be flagged in review.
- Spring Boot, Spring Framework, Spring Kafka and the Testcontainers integration move
  together through Boot's dependency management, so there is one version to bump.
- We miss whatever 4.2.0 adds. That is accepted until a concrete need appears.
- Staying one minor behind means we will eventually have to take a minor upgrade, and
  patch releases of 4.1.x need to be tracked for security fixes.

### When to revisit

Move to 4.2.x (or later) when any of these is true:

- A feature or bug fix in 4.2 is needed by a milestone (for example a Spring Kafka or
  Flyway change the outbox work needs).
- 4.1.x stops receiving fixes, or a CVE affects 4.1.3 and is only fixed in 4.2+.
- A dependency we want to add requires 4.2.
- The project reaches a milestone boundary with a green build, which is the cheapest
  moment to absorb an upgrade.

Revisit Java 21 separately when the stack needs a later LTS. A change to either version
should supersede this ADR with a new one rather than editing it.
