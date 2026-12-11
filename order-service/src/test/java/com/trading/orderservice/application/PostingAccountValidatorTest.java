package com.trading.orderservice.application;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Test;

import com.trading.orderservice.domain.AccountId;
import com.trading.orderservice.domain.AccountPurpose;
import com.trading.orderservice.domain.Asset;
import com.trading.orderservice.domain.CustomerOwner;
import com.trading.orderservice.domain.JournalEntry;
import com.trading.orderservice.domain.LedgerAccount;
import com.trading.orderservice.domain.Posting;

public class PostingAccountValidatorTest {

    @Test 
    void rejectsPostingForUnknownAccount() {
        var usd = new Asset("USD", 2);
        var knownId = new AccountId(UUID.randomUUID());
        var missingId = new AccountId(UUID.randomUUID());
        var owner = new CustomerOwner(UUID.randomUUID());
        var known = new LedgerAccount(knownId, owner, usd, AccountPurpose.AVAILABLE);

        var entry = new JournalEntry(List.of(
                new Posting(knownId, usd, new BigDecimal("-100.00")),
                new Posting(missingId, usd, new BigDecimal("100.00"))));

        assertThatThrownBy(() ->
                new PostingAccountValidator().validate(entry, Map.of(knownId, known)))
                .isInstanceOf(IllegalArgumentException.class);
    }


    // posting whose asset doesn't match its account's asset
        @Test
        void rejectsPostingWithMismatchedAsset() {
                // Arrange
                var usd = new Asset("USD", 2);
                var eur = new Asset("EUR", 2);
                var owner = new CustomerOwner(UUID.randomUUID());

                var usdAccountId = new AccountId(UUID.randomUUID());
                var eurAccountId = new AccountId(UUID.randomUUID());
                var usdAccount = new LedgerAccount(usdAccountId, owner, usd, AccountPurpose.AVAILABLE);
                var eurAccount = new LedgerAccount(eurAccountId, owner, eur, AccountPurpose.HELD);

                var entry = new JournalEntry(List.of(
                        new Posting(usdAccountId, eur, new BigDecimal("-100.00")),   // EUR posting on a USD account
                        new Posting(eurAccountId, eur, new BigDecimal("100.00"))));

                // Act and assert
                assertThatThrownBy(() -> new PostingAccountValidator()
                        .validate(entry, Map.of(usdAccountId, usdAccount, eurAccountId, eurAccount)))
                        .isInstanceOf(IllegalArgumentException.class)
                        .hasMessageContaining("Mismatched asset");
        }

        // happy path: all postings have matching accounts and assets
        @Test
        void acceptsEntryWhoseAccountsExistAndMatchAssets() {
                // Arrange
                var usd = new Asset("USD", 2);
                var owner = new CustomerOwner(UUID.randomUUID());
                var availableId = new AccountId(UUID.randomUUID());
                var heldId = new AccountId(UUID.randomUUID());
                var available = new LedgerAccount(availableId, owner, usd, AccountPurpose.AVAILABLE);
                var held = new LedgerAccount(heldId, owner, usd, AccountPurpose.HELD);

                var entry = new JournalEntry(List.of(
                        new Posting(availableId, usd, new BigDecimal("-100.00")),
                        new Posting(heldId, usd, new BigDecimal("100.00"))));

                // Act and assert
                assertThatCode(() -> new PostingAccountValidator()
                        .validate(entry, Map.of(availableId, available, heldId, held)))
                        .doesNotThrowAnyException();
        }
}
