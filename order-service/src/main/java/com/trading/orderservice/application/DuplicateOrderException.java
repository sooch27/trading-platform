package com.trading.orderservice.application;

/** An order with this id is already stored. */
public class DuplicateOrderException extends RuntimeException {

    public DuplicateOrderException(String message, Throwable cause) {
        super(message, cause);
    }
}
