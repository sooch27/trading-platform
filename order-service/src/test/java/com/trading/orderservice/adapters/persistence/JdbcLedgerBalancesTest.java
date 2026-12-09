package com.trading.orderservice.adapters.persistence;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.trading.orderservice.PostgresIntegrationTest;
import com.trading.orderservice.application.AccountNotFoundException;
import com.trading.orderservice.application.JournalEntryRepository;
import com.trading.orderservice.application.LedgerBalances;
import com.trading.orderservice.domain.AccountId;
import com.trading.orderservice.domain.AccountPurpose;
import com.trading.orderservice.domain.Asset;
import com.trading.orderservice.domain.CustomerOwner;
import com.trading.orderservice.domain.JournalEntry;
import com.trading.orderservice.domain.LedgerAccount;
import com.trading.orderservice.domain.Posting;

class JdbcLedgerBalancesTest extends PostgresIntegrationTest {

    @Autowired
    LedgerBalances balances;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    JournalEntryRepository entries;

    @ParameterizedTest
    @CsvSource({"USD, 0.00", "BTC, 0.00000000"})
    void zeroBalanceIsAtTheAssetsScale(String code, String expected) {
        var account = insertCustomerAccount(Asset.of(code));

        assertThat(balances.balanceOf(account.id())).isEqualTo(new BigDecimal(expected));
    
    }


    @Test
    void balanceIsTheSignedSumOfThePostings() {
        var account = insertCustomerAccount(Asset.of("USD"));
        var counterparty = insertCustomerAccount(Asset.of("USD"));

        transfer(counterparty, account, "100.00");   // account +100.00
        transfer(account, counterparty, "30.25");    // account -30.25

        assertThat(balances.balanceOf(account.id())).isEqualTo(new BigDecimal("69.75"));
        assertThat(balances.balanceOf(counterparty.id())).isEqualTo(new BigDecimal("-69.75"));
    }


    @Test
    void onlyThisAccountsPostingsCount() {
        var alice = insertCustomerAccount(Asset.of("USD"));
        var bob = insertCustomerAccount(Asset.of("USD"));
        var carol = insertCustomerAccount(Asset.of("USD"));

        transfer(bob, alice, "50.00");
        transfer(bob, carol, "20.00");

        assertThat(balances.balanceOf(alice.id())).isEqualTo(new BigDecimal("50.00"));
        assertThat(balances.balanceOf(carol.id())).isEqualTo(new BigDecimal("20.00"));
        assertThat(balances.balanceOf(bob.id())).isEqualTo(new BigDecimal("-70.00"));
    }


    @Test
    void unknownAccountIsReportedNotTreatedAsZero() {
        var unknown = new AccountId(UUID.randomUUID());

        assertThatThrownBy(() -> balances.balanceOf(unknown))
                .isInstanceOf(AccountNotFoundException.class)
                .hasMessageContaining(unknown.toString());
    }


        private void transfer(LedgerAccount from, LedgerAccount to, String amount) {
        entries.append(new JournalEntry(List.of(
                new Posting(from.id(), from.asset(), new BigDecimal(amount).negate()),
                new Posting(to.id(), to.asset(), new BigDecimal(amount)))));
    }
    
    private LedgerAccount insertCustomerAccount(Asset asset) {
        var customerId = UUID.randomUUID();
        var account = new LedgerAccount(new AccountId(UUID.randomUUID()), 
                                        new CustomerOwner(customerId), 
                                        asset, AccountPurpose.AVAILABLE);

        jdbc.sql("""
        INSERT INTO ledger_account (id, owner_type, customer_id, asset, purpose)
        VALUES (?, 'CUSTOMER', ?, ?, ?)
        """)
        .params(account.id().value(), customerId, asset.code(), account.purpose().name())
        .update();
        return account;

    }
}
