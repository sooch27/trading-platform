package com.trading.orderservice.application;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.trading.orderservice.LedgerFixtures;
import com.trading.orderservice.PostgresIntegrationTest;
import com.trading.orderservice.domain.AccountPurpose;
import com.trading.orderservice.domain.Asset;
import com.trading.orderservice.domain.JournalEntry;
import com.trading.orderservice.domain.LedgerAccount;
import com.trading.orderservice.domain.Posting;

public class HoldServiceIntegrationTest extends PostgresIntegrationTest{

    private static final Asset USD = new Asset("USD", 2);
    
    @Autowired
    JdbcClient jdbc;
   
    @Autowired
    HoldService holds;

    @Autowired
    LedgerBalances balances;

    @Autowired
    LedgerService ledger;

    @Test
    void holdMovesFundsFromAvailableToHeld() {
        var customerId = UUID.randomUUID();
        var available = LedgerFixtures.insertCustomerAccount(jdbc, customerId, USD, AccountPurpose.AVAILABLE);
        var held = LedgerFixtures.insertCustomerAccount(jdbc, customerId, USD, AccountPurpose.HELD);
        fund(available, "100.00");
        var orderId = UUID.randomUUID();

        var entryId = holds.hold(orderId, available.id(), held.id(), new BigDecimal("30.00"));

        assertThat(balances.balanceOf(available.id())).isEqualTo(new BigDecimal("70.00"));
        assertThat(balances.balanceOf(held.id())).isEqualTo(new BigDecimal("30.00"));
        var tag = jdbc.sql("SELECT order_id FROM journal_entry WHERE id = ?")
                .param(entryId).query(UUID.class).single();
        assertThat(tag).isEqualTo(orderId);
    }

    @Test
    void holdLargerThanAvailableIsRejectedAndWritesNothing() {
        var customerId = UUID.randomUUID();
        var available = LedgerFixtures.insertCustomerAccount(jdbc, customerId, USD, AccountPurpose.AVAILABLE);
        var held = LedgerFixtures.insertCustomerAccount(jdbc, customerId, USD, AccountPurpose.HELD);
        fund(available, "100.00");
        var orderId = UUID.randomUUID();

        assertThatThrownBy(() -> holds.hold(orderId, available.id(), held.id(), new BigDecimal("100.01")))
                .isInstanceOf(InsufficientFundsException.class);

        assertThat(balances.balanceOf(available.id())).isEqualTo(new BigDecimal("100.00"));
        // and: no journal_entry row has this order_id
        var count = jdbc.sql("SELECT COUNT(*) FROM journal_entry WHERE order_id = ?")
                .param(orderId).query(Integer.class).single();
        assertThat(count).isEqualTo(0);
    }

    // Test to ensure that concurrent holds do not overdraw the available balance
    // Twenty threads each try to hold 10.00 from a balance of 100.00, so exactly 10 should succeed.
    @Test
    @Timeout(value = 30, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    void concurrentHoldsNeverOverdraw() throws Exception {
        var customerId = UUID.randomUUID();
        var available = LedgerFixtures.insertCustomerAccount(jdbc, customerId, USD, AccountPurpose.AVAILABLE);
        var held = LedgerFixtures.insertCustomerAccount(jdbc, customerId, USD, AccountPurpose.HELD);
        fund(available, "100.00");

        var start = new CountDownLatch(1);
        var succeeded = 0;
        try (var pool = Executors.newFixedThreadPool(20)) {
            var results = IntStream.range(0, 20)
                    .mapToObj(i -> pool.submit(() -> {
                        start.await();
                        try {
                            holds.hold(UUID.randomUUID(), available.id(), held.id(), new BigDecimal("10.00"));
                            return true;
                        } catch (InsufficientFundsException e) {
                            return false;
                        }
                    }))
                    .toList();
            start.countDown();
            for (var result : results) {
                if (result.get()) succeeded++;
            }
        }

        assertThat(succeeded).isEqualTo(10);
        assertThat(balances.balanceOf(available.id())).isEqualTo(new BigDecimal("0.00"));
        assertThat(balances.balanceOf(held.id())).isEqualTo(new BigDecimal("100.00"));
    }


    @ParameterizedTest
    @ValueSource(strings = {"-50.00", "0.00"})
    void holdOfANonPositiveAmountIsRejectedAndWritesNothing(String amount) {
        var customerId = UUID.randomUUID();
        var available = LedgerFixtures.insertCustomerAccount(jdbc, customerId, USD, AccountPurpose.AVAILABLE);
        var held = LedgerFixtures.insertCustomerAccount(jdbc, customerId, USD, AccountPurpose.HELD);
        fund(available, "100.00");
        var orderId = UUID.randomUUID();

        assertThatThrownBy(() -> holds.hold(orderId, available.id(), held.id(), new BigDecimal(amount)))
                .isInstanceOf(IllegalArgumentException.class);

        var count = jdbc.sql("SELECT COUNT(*) FROM journal_entry WHERE order_id = ?")
                .param(orderId).query(Integer.class).single();
        assertThat(count).isZero();
    }
    
    private void fund(LedgerAccount account, String amount) {
        var source = LedgerFixtures.insertCustomerAccount(jdbc, UUID.randomUUID(), USD, AccountPurpose.AVAILABLE);
        ledger.post(new JournalEntry(List.of(
                new Posting(source.id(), USD, new BigDecimal(amount).negate()),
                new Posting(account.id(), USD, new BigDecimal(amount)))));
    }


}
