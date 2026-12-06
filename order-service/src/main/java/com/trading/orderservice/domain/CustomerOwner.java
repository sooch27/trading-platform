package com.trading.orderservice.domain;

import java.util.UUID;

public record CustomerOwner(UUID customerId) implements AccountOwner{

    public CustomerOwner {
        if (customerId == null) {
            throw new NullPointerException("customerId cannot be null");
        }
    }
}
