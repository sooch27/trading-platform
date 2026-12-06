package com.trading.orderservice.application;

import java.util.Map;

import com.trading.orderservice.domain.AccountId;
import com.trading.orderservice.domain.JournalEntry;
import com.trading.orderservice.domain.LedgerAccount;

public class PostingAccountValidator {
    public void validate(JournalEntry entry, Map<AccountId, LedgerAccount> accounts) {
        for (var posting : entry.postings()) {
            var account = accounts.get(posting.account());
            if (account == null) {
                throw new IllegalArgumentException("Unknown account: " + posting.account());
            }
            if (!posting.asset().equals(account.asset())) {
                throw new IllegalArgumentException("Mismatched asset for account: " + posting.account());
            }
        }
    }
}