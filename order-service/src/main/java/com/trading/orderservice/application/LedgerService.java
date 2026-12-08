package com.trading.orderservice.application;


import java.util.UUID;
import java.util.stream.Collectors;

import com.trading.orderservice.domain.JournalEntry;
import com.trading.orderservice.domain.Posting;

public class LedgerService {

    private final LedgerAccountRepository ledgerAccounts;
    private final JournalEntryRepository entries;
    private final PostingAccountValidator validator = new PostingAccountValidator();

    public LedgerService(LedgerAccountRepository ledgerAccounts, JournalEntryRepository entries) {
        this.ledgerAccounts = ledgerAccounts;
        this.entries = entries;
    }

    public UUID post(JournalEntry entry) {
        var ids = entry.postings().stream()
            .map(Posting::account)
            .collect(Collectors.toSet());

        var accounts = ledgerAccounts.findByIds(ids);

        validator.validate(entry, accounts);

        return entries.append(entry);

    }
}
