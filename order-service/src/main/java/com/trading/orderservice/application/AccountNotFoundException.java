package com.trading.orderservice.application;

import com.trading.orderservice.domain.AccountId;

public class AccountNotFoundException extends RuntimeException {

    public AccountNotFoundException(AccountId id) {
        super("no such account: " + id);
    }
}