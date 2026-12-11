package com.trading.orderservice.application;

import java.util.UUID;

import com.trading.orderservice.domain.JournalEntry;

/** Append-only store for journal entries. There is deliberately no update or delete. */
public interface JournalEntryRepository {

    /**
     * Stores the entry and all its postings atomically.
     *
     * @return the id assigned to the stored entry
     */
    UUID append(JournalEntry entry, UUID orderId);

    default UUID append(JournalEntry entry) {
        return append(entry, null); 
    }

    
}
