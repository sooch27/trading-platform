package com.trading.orderservice.domain;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Test;

public class OrderTest {

    private static final OrderId ORDER_ID = new OrderId(UUID.fromString("0192f2c0-0000-7000-8000-000000000001"));
    private static final AccountId ACCOUNT_ID = new AccountId(UUID.fromString("00000000-0000-4000-8000-0000000000a1"));

    private static Order newOrder() {
        return Order.place(ORDER_ID, ACCOUNT_ID, "BTC-USD", Side.BUY, new BigDecimal("0.50000000"), new BigDecimal("60000.00"));
    }

    @Test
    void placedOrderStartsAsNew() {
        Order order = newOrder();

        assertThat(order.status()).isEqualTo(OrderStatus.NEW);
        assertThat(order.filledQuantity()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void placedOrderCarriesTheGivenIdAndAccount() {
        Order order = newOrder();

        assertThat(order.id()).isEqualTo(ORDER_ID);
        assertThat(order.accountId()).isEqualTo(ACCOUNT_ID);
    }

    @Test
    void transitionsKeepIdAndAccount() {
        Order cancelled = newOrder().accept().cancel();

        assertThat(cancelled.id()).isEqualTo(ORDER_ID);
        assertThat(cancelled.accountId()).isEqualTo(ACCOUNT_ID);
    }

    @Test
    void placeRejectsMissingIdOrAccount() {
        assertThatThrownBy(() -> Order.place(null, ACCOUNT_ID, "BTC-USD", Side.BUY, BigDecimal.ONE, BigDecimal.ONE))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Order.place(ORDER_ID, null, "BTC-USD", Side.BUY, BigDecimal.ONE, BigDecimal.ONE))
                .isInstanceOf(NullPointerException.class);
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

    @Test
    void cancelMovesNewOrderToCancelledAndLeavesOriginalUnchanged() {
        Order order = newOrder();

        Order cancelled = order.cancel();

        assertThat(cancelled.status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order.status()).isEqualTo(OrderStatus.NEW);
    }

    @Test
    void cancelMovesAcceptedOrderToCancelled() {
        assertThat(newOrder().accept().cancel().status()).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    void cancelRejectedWhenOrderIsAlreadyCancelled() {
        Order cancelled = newOrder().cancel();

        assertThatThrownBy(cancelled::cancel)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("CANCELLED");
    }

    @Test
    void acceptRejectedWhenOrderIsCancelled() {
        Order cancelled = newOrder().cancel();

        assertThatThrownBy(cancelled::accept).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectMovesNewOrderToRejected() {
        assertThat(newOrder().reject().status()).isEqualTo(OrderStatus.REJECTED);
    }

    @Test
    void rejectNotAllowedOnceAccepted() {
        Order accepted = newOrder().accept();

        assertThatThrownBy(accepted::reject).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectedOrderIsTerminal() {
        Order rejected = newOrder().reject();

        assertThatThrownBy(rejected::cancel).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(rejected::accept).isInstanceOf(IllegalStateException.class);
    }
}
