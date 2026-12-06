package com.trading.orderservice.domain;

import java.math.BigDecimal;

public record Order(
        String symbol,
        Side side,
        BigDecimal quantity,
        BigDecimal limitPrice,
        BigDecimal filledQuantity,
        OrderStatus status) {

    public static Order place(String symbol, Side side, BigDecimal quantity, BigDecimal limitPrice) {
        return new Order(symbol, side, quantity, limitPrice, BigDecimal.ZERO, OrderStatus.NEW);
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
        return new Order(symbol, side, quantity, limitPrice, filledQuantity, next);
    }
}
