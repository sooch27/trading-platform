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
