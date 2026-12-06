package com.trading.orderservice.domain;

import java.math.BigDecimal;
import java.util.Objects;

public record Order(
        OrderId id,
        AccountId accountId,
        String symbol,
        Side side,
        BigDecimal quantity,
        BigDecimal limitPrice,
        BigDecimal filledQuantity,
        OrderStatus status) {

    public Order {
        Objects.requireNonNull(id, "Order id cannot be null");
        Objects.requireNonNull(accountId, "Order account cannot be null");
    }

    public static Order place(
            OrderId id, AccountId accountId, String symbol, Side side, BigDecimal quantity, BigDecimal limitPrice) {
        return new Order(id, accountId, symbol, side, quantity, limitPrice, BigDecimal.ZERO, OrderStatus.NEW);
    }

    public Order accept() {
        return transitionTo(OrderStatus.ACCEPTED);
    }

    public Order cancel() {
        return transitionTo(OrderStatus.CANCELLED);
    }

    public Order reject() {
        return transitionTo(OrderStatus.REJECTED);
    }

    private Order transitionTo(OrderStatus next) {
        if (!status.allowedNext().contains(next)) {
            throw new IllegalStateException("cannot move order from " + status + " to " + next);
        }
        return new Order(id, accountId, symbol, side, quantity, limitPrice, filledQuantity, next);
    }
}
