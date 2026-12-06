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
}
