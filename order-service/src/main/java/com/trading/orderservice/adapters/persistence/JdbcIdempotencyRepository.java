package com.trading.orderservice.adapters.persistence;

import com.trading.orderservice.application.IdempotencyRecord;
import com.trading.orderservice.application.IdempotencyRepository;
import com.trading.orderservice.domain.AccountId;
import com.trading.orderservice.domain.OrderId;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcIdempotencyRepository implements IdempotencyRepository {

    private final JdbcClient jdbc;

    JdbcIdempotencyRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void save(IdempotencyRecord record) {
        jdbc.sql("""
                INSERT INTO idempotency_keys
                    (account_id, idempotency_key, request_hash, order_id, response_status, response_body)
                VALUES (:accountId, :key, :requestHash, :orderId, :responseStatus, CAST(:responseBody AS jsonb))
                """)
                .param("accountId", record.accountId().value())
                .param("key", record.key())
                .param("requestHash", record.requestHash())
                .param("orderId", record.orderId().value())
                .param("responseStatus", record.responseStatus())
                .param("responseBody", record.responseBody())
                .update();
    }

    @Override
    public Optional<IdempotencyRecord> find(AccountId accountId, String key) {
        return jdbc.sql("""
                SELECT request_hash, order_id, response_status, response_body
                FROM idempotency_keys
                WHERE account_id = :accountId AND idempotency_key = :key
                """)
                .param("accountId", accountId.value())
                .param("key", key)
                .query((rs, rowNum) -> new IdempotencyRecord(
                        accountId,
                        key,
                        rs.getString("request_hash"),
                        new OrderId(rs.getObject("order_id", UUID.class)),
                        rs.getInt("response_status"),
                        rs.getString("response_body")))
                .optional();
    }
}
