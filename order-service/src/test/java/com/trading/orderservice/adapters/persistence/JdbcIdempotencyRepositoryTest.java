package com.trading.orderservice.adapters.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.trading.orderservice.PostgresIntegrationTest;
import com.trading.orderservice.application.IdempotencyRecord;
import com.trading.orderservice.application.IdempotencyRepository;
import com.trading.orderservice.application.OrderRepository;
import com.trading.orderservice.domain.AccountId;
import com.trading.orderservice.domain.Order;
import com.trading.orderservice.domain.OrderId;
import com.trading.orderservice.domain.Side;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class JdbcIdempotencyRepositoryTest extends PostgresIntegrationTest {

    @Autowired
    IdempotencyRepository keys;

    @Autowired
    OrderRepository orders;

    @Test
    void savedKeyCanBeFoundAgain() {
        AccountId account = new AccountId(UUID.randomUUID());
        Order order = Order.place(OrderId.newId(), account, "BTC-USD", Side.BUY,
                new BigDecimal("0.50000000"), new BigDecimal("60000.00"));
        orders.insert(order); // idempotency_keys.order_id references orders.id

        keys.save(new IdempotencyRecord(account, "key-1", "hash-1", order.id(), 201, "{}"));

        assertThat(keys.find(account, "key-1")).hasValueSatisfying(found -> {
            assertThat(found.requestHash()).isEqualTo("hash-1");
            assertThat(found.orderId()).isEqualTo(order.id());
            assertThat(found.responseStatus()).isEqualTo(201);
        });
    }
}
