package com.trading.orderservice.application;

import java.math.BigDecimal;

import com.trading.orderservice.domain.AccountId;

/**
 * InsufficientFundsException
 */
public class InsufficientFundsException extends RuntimeException {

    public InsufficientFundsException(AccountId accountId, BigDecimal amount) {
        super("Insufficient funds in account " + accountId + " for amount " + amount);
    }
}
