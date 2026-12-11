package com.trading.orderservice.application;


import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trading.orderservice.domain.JournalEntry;
import com.trading.orderservice.domain.Posting;

@Service
public class LedgerService {

    private final LedgerAccountRepository ledgerAccounts;
    private final JournalEntryRepository entries;
    private final PostingAccountValidator validator = new PostingAccountValidator();

    public LedgerService(LedgerAccountRepository ledgerAccounts, JournalEntryRepository entries) {
        this.ledgerAccounts = ledgerAccounts;
        this.entries = entries;
    }

    @Transactional
    public UUID post(JournalEntry entry, UUID orderId){
        var ids = entry.postings().stream()
            .map(Posting::account)
            .collect(Collectors.toSet());

        var accounts = ledgerAccounts.findByIds(ids);

        validator.validate(entry, accounts);

        return entries.append(entry, orderId);
    }
    @Transactional
    public UUID post(JournalEntry entry) {
        return post(entry, null);
    }
}
