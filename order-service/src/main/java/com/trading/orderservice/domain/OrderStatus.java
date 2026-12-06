package com.trading.orderservice.domain;

import java.util.EnumSet;
import java.util.Set;

public enum OrderStatus {
    NEW,
    ACCEPTED,
    CANCELLED,
    REJECTED;

    public Set<OrderStatus> allowedNext() {
        return switch (this) {
            case NEW -> EnumSet.of(ACCEPTED, CANCELLED, REJECTED);
            case ACCEPTED -> EnumSet.of(CANCELLED);
            case CANCELLED, REJECTED -> EnumSet.noneOf(OrderStatus.class);
        };
    }
}
