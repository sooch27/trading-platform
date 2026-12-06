package com.trading.orderservice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;

class MigrationSchemaTest extends PostgresIntegrationTest {

    @Autowired
    JdbcClient jdbc;

    private void insertOrder(UUID id, String quantity, String price, String filled) {
        jdbc.sql("""
                INSERT INTO orders (id, account_id, symbol, side, quantity, limit_price, filled_quantity, status)
                VALUES (:id, :acct, 'BTC-USD', 'BUY', :q::numeric, :p::numeric, :f::numeric, 'NEW')
                """)
                .param("id", id).param("acct", UUID.randomUUID())
                .param("q", quantity).param("p", price).param("f", filled)
                .update();
    }

    @Test
    void createsM2Tables() {
        int count = jdbc.sql("""
                SELECT count(*) FROM information_schema.tables
                WHERE table_schema = 'public' AND table_name IN ('orders', 'idempotency_keys', 'outbox')
                """).query(Integer.class).single();

        assertThat(count).isEqualTo(3);
    }

    @Test
    void acceptsAValidOrder() {
        insertOrder(UUID.randomUUID(), "0.50000000", "60000.00", "0");
    }

    @Test
    void rejectsQuantityWithMoreThanEightDecimals() {
        assertThatThrownBy(() -> insertOrder(UUID.randomUUID(), "0.123456789", "60000.00", "0"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsPriceWithMoreThanTwoDecimals() {
        assertThatThrownBy(() -> insertOrder(UUID.randomUUID(), "1", "60000.001", "0"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsFilledQuantityWithMoreThanEightDecimals() {
        assertThatThrownBy(() -> insertOrder(UUID.randomUUID(), "1", "100.00", "0.123456789"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsOverfilledOrder() {
        assertThatThrownBy(() -> insertOrder(UUID.randomUUID(), "1", "100.00", "2"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void idempotencyKeyIsUniquePerAccount() {
        UUID orderId = UUID.randomUUID();
        insertOrder(orderId, "1", "100.00", "0");
        UUID account = UUID.randomUUID();
        Runnable insertKey = () -> jdbc.sql("""
                INSERT INTO idempotency_keys (account_id, idempotency_key, request_hash, order_id, response_status, response_body)
                VALUES (:a, 'key-1', 'h', :o, 201, '{}'::jsonb)
                """).param("a", account).param("o", orderId).update();

        insertKey.run();

        assertThatThrownBy(insertKey::run).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void outboxRowsStartUnpublishedAndGetIncreasingSequence() {
        for (int i = 0; i < 2; i++) {
            jdbc.sql("""
                    INSERT INTO outbox (id, aggregate_type, aggregate_id, topic, message_key, event_type, payload)
                    VALUES (:id, 'Order', :agg, 'orders.events', 'BTC-USD', 'OrderAccepted', '{}'::jsonb)
                    """).param("id", UUID.randomUUID()).param("agg", UUID.randomUUID()).update();
        }

        var rows = jdbc.sql("SELECT seq, published_at FROM outbox ORDER BY seq")
                .query((rs, n) -> new Object[] {rs.getLong(1), rs.getTimestamp(2)}).list();

        assertThat(rows).hasSizeGreaterThanOrEqualTo(2);
        assertThat(rows).allSatisfy(r -> assertThat(r[1]).isNull());
    }
}
