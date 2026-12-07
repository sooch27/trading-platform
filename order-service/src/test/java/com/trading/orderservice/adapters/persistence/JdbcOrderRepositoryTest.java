package com.trading.orderservice.adapters.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.trading.orderservice.PostgresIntegrationTest;
import com.trading.orderservice.application.DuplicateOrderException;
import com.trading.orderservice.application.OptimisticLockException;
import com.trading.orderservice.application.OrderRepository;
import com.trading.orderservice.application.Versioned;
import com.trading.orderservice.domain.AccountId;
import com.trading.orderservice.domain.Order;
import com.trading.orderservice.domain.OrderId;
import com.trading.orderservice.domain.OrderStatus;
import com.trading.orderservice.domain.Side;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class JdbcOrderRepositoryTest extends PostgresIntegrationTest {

    @Autowired
    OrderRepository orders;

    private static Order newOrder() {
        return Order.place(OrderId.newId(), new AccountId(UUID.randomUUID()), "BTC-USD", Side.BUY,
                new BigDecimal("0.50000000"), new BigDecimal("60000.00"));
    }

    @Test
    void insertedOrderIsFoundAtVersionZero() {
        Order order = newOrder();

        orders.insert(order);

        Versioned<Order> found = orders.find(order.id()).orElseThrow();
        assertThat(found.value()).isEqualTo(order);
        assertThat(found.version()).isZero();
    }

    @Test
    void findReturnsEmptyForUnknownId() {
        assertThat(orders.find(OrderId.newId())).isEmpty();
    }

    @Test
    void insertingTheSameIdTwiceFails() {
        Order order = newOrder();
        orders.insert(order);

        assertThatThrownBy(() -> orders.insert(order)).isInstanceOf(DuplicateOrderException.class);
    }

    @Test
    void updatePersistsTheTransitionAndBumpsTheVersion() {
        Order order = newOrder();
        orders.insert(order);
        Versioned<Order> loaded = orders.find(order.id()).orElseThrow();

        Versioned<Order> saved = orders.update(loaded, loaded.value().accept());

        assertThat(saved.version()).isEqualTo(1);
        Versioned<Order> reloaded = orders.find(order.id()).orElseThrow();
        assertThat(reloaded.value().status()).isEqualTo(OrderStatus.ACCEPTED);
        assertThat(reloaded.version()).isEqualTo(1);
    }

    @Test
    void secondWriterWithAStaleVersionIsRejectedAndFirstWriteSurvives() {
        Order order = newOrder();
        orders.insert(order);
        Versioned<Order> copyA = orders.find(order.id()).orElseThrow();
        Versioned<Order> copyB = orders.find(order.id()).orElseThrow();

        orders.update(copyA, copyA.value().cancel());

        assertThatThrownBy(() -> orders.update(copyB, copyB.value().accept()))
                .isInstanceOf(OptimisticLockException.class);
        assertThat(orders.find(order.id()).orElseThrow().value().status()).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    void updatingAnOrderThatDoesNotExistFails() {
        Versioned<Order> ghost = new Versioned<>(newOrder(), 0);

        assertThatThrownBy(() -> orders.update(ghost, ghost.value().accept()))
                .isInstanceOf(OptimisticLockException.class);
    }
}
