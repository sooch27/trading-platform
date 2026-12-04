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
