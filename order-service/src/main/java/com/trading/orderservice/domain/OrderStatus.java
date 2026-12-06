package com.trading.orderservice.domain;

import java.util.EnumSet;
import java.util.Set;

public enum OrderStatus {
    NEW,
    ACCEPTED;

    public Set<OrderStatus> allowedNext() {
        return switch (this) {
            case NEW -> EnumSet.of(ACCEPTED);
            case ACCEPTED -> EnumSet.noneOf(OrderStatus.class);
        };
    }
}
