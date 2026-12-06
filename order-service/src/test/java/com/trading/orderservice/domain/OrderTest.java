package com.trading.orderservice.domain;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Test;

public class OrderTest {

    private static Order newOrder() {
        return Order.place("BTC-USD", Side.BUY, new BigDecimal("0.50000000"), new BigDecimal("60000.00"));
    }

    @Test
    void placedOrderStartsAsNew() {
        Order order = newOrder();

        assertThat(order.status()).isEqualTo(OrderStatus.NEW);
        assertThat(order.filledQuantity()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void acceptMovesNewOrderToAcceptedAndLeavesOriginalUnchanged() {
        Order order = newOrder();

        Order accepted = order.accept();

        assertThat(accepted.status()).isEqualTo(OrderStatus.ACCEPTED);
        assertThat(order.status()).isEqualTo(OrderStatus.NEW);
        assertThat(accepted).usingRecursiveComparison()
                .ignoringFields("status")
                .isEqualTo(order);
    }

    @Test
    void acceptRejectedWhenOrderIsAlreadyAccepted() {
        Order accepted = newOrder().accept();

        assertThatThrownBy(accepted::accept)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ACCEPTED");
    }
}
