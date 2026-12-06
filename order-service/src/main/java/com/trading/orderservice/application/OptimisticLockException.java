package com.trading.orderservice.application;

/** The row changed (or vanished) between load and save. Callers retry or answer 409. */
public class OptimisticLockException extends RuntimeException {

    public OptimisticLockException(String message) {
        super(message);
    }
}
