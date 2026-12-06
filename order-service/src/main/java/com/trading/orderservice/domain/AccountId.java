package com.trading.orderservice.domain;
import java.util.UUID;
/**
 * AccountId
 */
public record AccountId(UUID value) {

    public AccountId {
        if (value == null) {
            throw new NullPointerException("AccountId cannot be null");
        }
    }


}
