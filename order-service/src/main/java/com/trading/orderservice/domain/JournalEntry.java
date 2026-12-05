package com.trading.orderservice.domain;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public record JournalEntry(List<Posting> postings) {

    public JournalEntry {
        postings = List.copyOf(postings);

        if (postings.size() < 2) {
            throw new IllegalArgumentException(
                    "journal entry must have at least two postings");
        }

        Map<Asset, BigDecimal> totals = new HashMap<>();

        for (Posting posting : postings) {
            if (posting.amount().signum() == 0) {
                throw new IllegalArgumentException("posting amount cannot be zero");
            }

            totals.merge(posting.asset(), posting.amount(), BigDecimal::add);
        }

        for (Map.Entry<Asset, BigDecimal> total : totals.entrySet()) {
            if (total.getValue().compareTo(BigDecimal.ZERO) != 0) {
                throw new IllegalArgumentException(
                        "postings do not sum to zero for asset " + total.getKey().code());
            }
        }
    }
}