package com.trading.orderservice.adapters.persistence;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.trading.orderservice.PostgresIntegrationTest;
import com.trading.orderservice.application.LedgerAccountRepository;
import com.trading.orderservice.domain.AccountId;
import com.trading.orderservice.domain.AccountPurpose;
import com.trading.orderservice.domain.Asset;
import com.trading.orderservice.domain.CustomerOwner;
import com.trading.orderservice.domain.LedgerAccount;
import com.trading.orderservice.domain.SystemOwner;

class JdbcLedgerAccountRepositoryTest extends PostgresIntegrationTest {

    @Autowired
    LedgerAccountRepository repository;

    @Autowired
    JdbcClient jdbc;

    @Test
    void findsExistingAccountsAndLeavesOutUnknownIds() {
        var customer = new LedgerAccount(
                new AccountId(UUID.randomUUID()),
                new CustomerOwner(UUID.randomUUID()),
                new Asset("USD", 2),
                AccountPurpose.AVAILABLE);
        var system = new LedgerAccount(
                new AccountId(UUID.randomUUID()),
                SystemOwner.INSTANCE,
                new Asset("BTC", 8),
                AccountPurpose.FEES);
        insert(customer);
        insert(system);
        var unknown = new AccountId(UUID.randomUUID());

        var found = repository.findByIds(Set.of(customer.id(), system.id(), unknown));

        assertThat(found).containsExactlyInAnyOrderEntriesOf(Map.of(
                customer.id(), customer,
                system.id(), system));
    }

    private void insert(LedgerAccount account) {
        var customerId = account.owner() instanceof CustomerOwner owner ? owner.customerId() : null;

        jdbc.sql("""
                INSERT INTO ledger_account (id, owner_type, customer_id, asset, purpose)
                VALUES (?, ?, ?, ?, ?)
                """)
                .params(account.id().value(), customerId == null ? "SYSTEM" : "CUSTOMER", customerId,
                        account.asset().code(), account.purpose().name())
                .update();
    }
}