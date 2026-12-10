package com.trading.orderservice.adapters.persistence;

import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.trading.orderservice.application.JournalEntryRepository;
import com.trading.orderservice.domain.JournalEntry;
import com.trading.orderservice.domain.Posting;

@Repository
class JdbcJournalEntryRepository implements JournalEntryRepository {

    private final JdbcClient jdbc;

    JdbcJournalEntryRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    // One transaction for the header and every posting. A caller's transaction is
    // joined (REQUIRED is the default), so later writes can commit together with this.
    @Override
    @Transactional
    public UUID append(JournalEntry entry, UUID orderId) {
        var entryId = UUID.randomUUID();
        jdbc.sql("INSERT INTO journal_entry (id, order_id) VALUES (?, ?)")
                .params(entryId, orderId)
                .update();

        for (var posting : entry.postings()) {
            insert(entryId, posting);
        }

        return entryId;
    }

    private void insert(UUID entryId, Posting posting) {
        jdbc.sql("INSERT INTO posting (entry_id, account_id, asset, amount) VALUES (?, ?, ?, ?)")
                .params(entryId, posting.account().value(), posting.asset().code(), posting.amount())
                .update(); 
    }

    @Override
    @Transactional
    public UUID append(JournalEntry entry) {
        return append(entry, null);
    }
}