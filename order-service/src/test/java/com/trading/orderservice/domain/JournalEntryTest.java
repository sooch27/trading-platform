package com.trading.orderservice.domain;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Test;

public class JournalEntryTest {
   
    private static final Asset USD =    new Asset("USD", 2);     // your asset type, scale 2
    private static final AccountId AVAILABLE = new AccountId("customer-1:USD:available");
    private static final AccountId  HELD =new AccountId("customer-1:USD:held");

    private static Posting posting(AccountId account, Asset asset, String amount) {
        return new Posting(account, asset, new BigDecimal(amount));
    }


    @Test
    void accceptsBalancedTransferOfOneAsset() {
        // Arrange: -100.00 from AVAILABLE, +100.00 to HELD
        // Act: create a journal entry with the postings
        // assert: entry exposes both postings
        Posting out = posting(AVAILABLE, USD, "-100.00"); // -100.00
        Posting in = posting(HELD, USD, "100.00"); // +100.00
        JournalEntry entry = new JournalEntry(List.of(out, in));

        assertThat(entry.postings()).containsExactly(out, in);
    }

    @Test 
    void rejectsEntryWhoseUsdPostingDonotSumtoZero() {
        // Arrange: 
        Posting out = posting(AVAILABLE, USD, "-100.00");
        Posting in = posting(HELD, USD, "50.00");
        // Act & Assert: 
        assertThatThrownBy(() -> new JournalEntry(List.of(out, in)))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("postings do not sum to zero for asset USD");
    }

    // Test that an entry with less than two postings is rejected
    @Test
    void rejectsEntryWithLessThanTwoPostings() {
        Posting out = posting(AVAILABLE, USD, "-100.00");
        assertThatThrownBy(() -> new JournalEntry(List.of(out)))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("journal entry must have at least two postings");
    }
    // prove that different assets are handled separately
    @Test
    void acceptsBalancedTransferOfDifferentAssets() {
        Asset EUR = new Asset("EUR", 2);
        AccountId EUR_AVAILABLE = new AccountId("customer-1:EUR:available");
        AccountId EUR_HELD = new AccountId("customer-1:EUR:held");

        Posting usdOut = posting(AVAILABLE, USD, "-100.00");
        Posting usdIn = posting(HELD, USD, "100.00");
        Posting eurOut = posting(EUR_AVAILABLE, EUR, "-50.00");
        Posting eurIn = posting(EUR_HELD, EUR, "50.00");

        JournalEntry entry = new JournalEntry(List.of(usdOut, usdIn, eurOut, eurIn));
        assertThat(entry.postings()).containsExactly(usdOut, usdIn, eurOut, eurIn);
    }


    // different assets cannot cancel each other out
    @Test
    void rejectsEntryWhereDifferentAssetsCancelOnlyAsNumbers() {
    Asset btc = new Asset("BTC", 8);
    AccountId btcHeld = new AccountId("customer-1:BTC:held");

    Posting usdOut = posting(AVAILABLE, USD, "-100.00");
    Posting btcIn = posting(btcHeld, btc, "100.00000000");

    assertThatThrownBy(() -> new JournalEntry(List.of(usdOut, btcIn)))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("postings do not sum to zero for asset");
}


    // more than two postings are allowed as long as they balance for each asset
    @Test
    void acceptsThreePostingsThatBalance() {
        AccountId other = new AccountId("customer-1:USD:other");
        Posting out = posting(AVAILABLE, USD, "-100.00");
        Posting firstIn = posting(HELD, USD, "60.00");
        Posting secondIn = posting(other, USD, "40.00");

        JournalEntry entry = new JournalEntry(List.of(out, firstIn, secondIn));

        assertThat(entry.postings()).containsExactly(out, firstIn, secondIn);
    }


    // empty entry
    @Test
    void rejectsEmptyEntry() {
        assertThatThrownBy(() -> new JournalEntry(List.of()))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("journal entry must have at least two postings");
    }

    @Test
void rejectsZeroAmountPosting() {
    Posting out = posting(AVAILABLE, USD, "-100.00");
    Posting in = posting(HELD, USD, "100.00");

    assertThatThrownBy(() -> new JournalEntry(List.of(
            out, in, posting(HELD, USD, "0.00"))))
            .isInstanceOf(IllegalArgumentException.class);
}

        @Test
void rejectsNullPostingsList() {
    assertThatThrownBy(() -> new JournalEntry(null))
            .isInstanceOf(NullPointerException.class);
}

    @Test
    void rejectsNullPosting() {
        Posting out = posting(AVAILABLE, USD, "-100.00");

        assertThatThrownBy(() -> new JournalEntry(Arrays.asList(out, null)))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void copiesTheCallersPostings() {
        Posting out = posting(AVAILABLE, USD, "-100.00");
        Posting in = posting(HELD, USD, "100.00");
        List<Posting> callerList = new ArrayList<>(List.of(out, in));

        JournalEntry entry = new JournalEntry(callerList);
        callerList.clear();

        assertThat(entry.postings()).containsExactly(out, in);
    }

    @Test
    void rejectsPostingWithMissingAccount() {
        assertThatThrownBy(() -> new Posting(null, USD, new BigDecimal("1.00")))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void rejectsPostingWithMissingAsset() {
        assertThatThrownBy(() -> new Posting(AVAILABLE, null, new BigDecimal("1.00")))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void rejectsPostingWithMissingAmount() {
        assertThatThrownBy(() -> new Posting(AVAILABLE, USD, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void rejectsFractionalCent() {
        assertThatThrownBy(() -> posting(AVAILABLE, USD, "0.001"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void normalizesUsdAmountWithFewerDecimalPlaces() {
        Posting posting = posting(AVAILABLE, USD, "100.0");

        assertThat(posting.amount()).isEqualTo(new BigDecimal("100.00"));
    }
}
