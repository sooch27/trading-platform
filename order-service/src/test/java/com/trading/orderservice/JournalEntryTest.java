package com.trading.orderservice;

import org.junit.jupiter.api.Test;

public class JournalEntryTest {
   
    private static final Asset USD = ...;       // your asset type, scale 2
    private static final AccountId AVAILABLE = ...;
    private static final AccountId  HELD = ...;

    private static Posting posting(AccountId accountId, Asset asset, long amount) {...}


    @Test
    void accceptsBalancedTransferOfOneAsset() {
        // Arrange: -100.00 from AVAILABLE, +100.00 to HELD
        // Act: create a journal entry with the postings
        // assert: entry exposes both postings
        Posting out = posting(AVAILABLE, USD, -10000); // -100.00
        Posting in = posting(HELD, USD, 10000); // +100.00
        JournalEntry entry = new JournalEntry(out, in);

        assertThat(entry.postings()).containsExactly(out, in);
    }

    @Test 
    void rejectsEntryWhoseUsdPostingDonotSumtoZero() {
        // Arrange: 

        // Act & Assert: 
    }
}
