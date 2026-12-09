package com.trading.orderservice.application;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import com.trading.orderservice.PostgresIntegrationTest;
import com.trading.orderservice.domain.AccountId;
import com.trading.orderservice.domain.AccountPurpose;
import com.trading.orderservice.domain.Asset;
import com.trading.orderservice.domain.CustomerOwner;
import com.trading.orderservice.domain.JournalEntry;
import com.trading.orderservice.domain.LedgerAccount;
import com.trading.orderservice.domain.Posting;

public class LedgerServiceIntegrationTest extends PostgresIntegrationTest{

    private static final Asset USD = Asset.of("USD");

    @Autowired
    LedgerService service;

    @Autowired
    JdbcClient jdbc;

    @MockitoSpyBean
    LedgerAccountRepository accountRepository;

@Test
void postStoresTheEntry() {
    var from = insertCustomerAccount();
    var to = insertCustomerAccount();

    var entryId = service.post(new JournalEntry(List.of(
            new Posting(from.id(), USD, new BigDecimal("-10.00")),
            new Posting(to.id(), USD, new BigDecimal("10.00")))));

    var count = jdbc.sql("SELECT count(*) FROM posting WHERE entry_id = ?")
            .param(entryId)
            .query(Long.class)
            .single();
    assertThat(count).isEqualTo(2);
    assertThat(amountFor(entryId, from)).isEqualByComparingTo("-10.00");
    assertThat(amountFor(entryId, to)).isEqualByComparingTo("10.00");
}

private LedgerAccount insertCustomerAccount() {
    var customerId = UUID.randomUUID();
    var account = new LedgerAccount(
            new AccountId(UUID.randomUUID()),
            new CustomerOwner(customerId),
            USD,
            AccountPurpose.AVAILABLE);

    jdbc.sql("""
            INSERT INTO ledger_account (id, owner_type, customer_id, asset, purpose)
            VALUES (?, 'CUSTOMER', ?, ?, ?)
            """)
            .params(account.id().value(), customerId, USD.code(), account.purpose().name())
            .update();
    return account;
}

private BigDecimal amountFor(UUID entryId, LedgerAccount account) {
    return jdbc.sql("SELECT amount FROM posting WHERE entry_id = ? AND account_id = ?")
            .params(entryId, account.id().value())
            .query(BigDecimal.class)
            .single();
    }
}