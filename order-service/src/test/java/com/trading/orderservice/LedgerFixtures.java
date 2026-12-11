package com.trading.orderservice;

import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;

import com.trading.orderservice.domain.AccountId;
import com.trading.orderservice.domain.AccountPurpose;
import com.trading.orderservice.domain.Asset;
import com.trading.orderservice.domain.CustomerOwner;
import com.trading.orderservice.domain.LedgerAccount;

public final class LedgerFixtures {
    private LedgerFixtures() {}

    public static LedgerAccount insertCustomerAccount(
            JdbcClient jdbc, UUID customerId, Asset asset, AccountPurpose purpose) {
        var account = new LedgerAccount(
                new AccountId(UUID.randomUUID()), new CustomerOwner(customerId), asset, purpose);
        jdbc.sql("""
                INSERT INTO ledger_account (id, owner_type, customer_id, asset, purpose)
                VALUES (?, 'CUSTOMER', ?, ?, ?)
                """)
                .params(account.id().value(), customerId, asset.code(), purpose.name())
                .update();
        return account;
    }
}
