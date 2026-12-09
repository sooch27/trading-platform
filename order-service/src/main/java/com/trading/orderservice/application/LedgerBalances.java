package com.trading.orderservice.application;

import java.math.BigDecimal;

import com.trading.orderservice.domain.AccountId;

public interface LedgerBalances {

    BigDecimal balanceOf(AccountId id);

}
