package com.trading.orderservice.adapters.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.trading.orderservice.PostgresIntegrationTest;
import com.trading.orderservice.application.JournalEntryRepository;
import com.trading.orderservice.domain.AccountId;
import com.trading.orderservice.domain.Asset;
import com.trading.orderservice.domain.JournalEntry;
import com.trading.orderservice.domain.Posting;

// Not @Transactional on purpose: a test-managed transaction would hide whether
// append() commits and rolls back on its own.
class JdbcJournalEntryRepositoryTest extends PostgresIntegrationTest {

    private static final Asset USD = new Asset("USD", 2);
    private static final Asset BTC = new Asset("BTC", 8);

    @Autowired
    JournalEntryRepository repository;

    @Autowired
    JdbcClient jdbc;

    @Test
    void appendStoresEveryPosting() {
        var from = createAccount(USD);
        var to = createAccount(USD);

        var entryId = repository.append(transfer(from, to, USD, "100.00"));

        assertThat(amounts(entryId, from)).singleElement()
                .satisfies(amount -> assertThat(amount).isEqualByComparingTo("-100.00"));
        assertThat(amounts(entryId, to)).singleElement()
                .satisfies(amount -> assertThat(amount).isEqualByComparingTo("100.00"));
    }

    @Test
    void failureOnSecondPostingRollsBackTheWholeEntry() {
        var existing = createAccount(USD);
        var missing = new AccountId(UUID.randomUUID());
        long entriesBefore = entryCount();

        assertThatThrownBy(() -> repository.append(transfer(existing, missing, USD, "100.00")))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThat(postingCount(existing)).isZero();
        assertThat(entryCount()).isEqualTo(entriesBefore);
    }

    @Test
    void databaseRejectsPostingWhoseAssetDiffersFromItsAccount() {
        var usdAccount = createAccount(USD);
        var btcAccount = createAccount(BTC);

        // Balanced in BTC, so only the database can object to the USD account.
        assertThatThrownBy(() -> repository.append(transfer(btcAccount, usdAccount, BTC, "1.00000000")))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasStackTraceContaining("posting_account_asset_fk");
    }

    @Test
    void storedPostingsCannotBeUpdatedOrDeleted() {
        var from = createAccount(USD);
        var to = createAccount(USD);
        var entryId = repository.append(transfer(from, to, USD, "100.00"));

        assertThatThrownBy(() -> jdbc.sql("UPDATE posting SET amount = 1 WHERE entry_id = ?")
                .param(entryId)
                .update())
                .isInstanceOf(DataAccessException.class)
                .hasStackTraceContaining("append-only");
        assertThatThrownBy(() -> jdbc.sql("DELETE FROM posting WHERE entry_id = ?")
                .param(entryId)
                .update())
                .isInstanceOf(DataAccessException.class)
                .hasStackTraceContaining("append-only");
    }

    private static JournalEntry transfer(AccountId from, AccountId to, Asset asset, String amount) {
        var value = new BigDecimal(amount);
        return new JournalEntry(List.of(
                new Posting(from, asset, value.negate()),
                new Posting(to, asset, value)));
    }

    /** A fresh customer each time, so the one-account-per-slot index never collides. */
    private AccountId createAccount(Asset asset) {
        var id = new AccountId(UUID.randomUUID());
        jdbc.sql("""
                INSERT INTO ledger_account (id, owner_type, customer_id, asset, purpose)
                VALUES (?, 'CUSTOMER', ?, ?, 'AVAILABLE')
                """)
                .params(id.value(), UUID.randomUUID(), asset.code())
                .update();
        return id;
    }

    private List<BigDecimal> amounts(UUID entryId, AccountId account) {
        return jdbc.sql("SELECT amount FROM posting WHERE entry_id = ? AND account_id = ?")
                .params(entryId, account.value())
                .query(BigDecimal.class)
                .list();
    }

    private long postingCount(AccountId account) {
        return jdbc.sql("SELECT count(*) FROM posting WHERE account_id = ?")
                .param(account.value())
                .query(Long.class)
                .single();
    }

    // Safe only while tests run sequentially, which is the JUnit default.
    private long entryCount() {
        return jdbc.sql("SELECT count(*) FROM journal_entry")
                .query(Long.class)
                .single();
    }
}
