package com.trading.orderservice.application;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trading.orderservice.domain.AccountId;
import com.trading.orderservice.domain.JournalEntry;
import com.trading.orderservice.domain.Posting;

@Service
public class HoldService {

    private final LedgerAccountRepository accounts;
    private final LedgerBalances balances;
    private final LedgerService ledger;

    public HoldService(LedgerAccountRepository accounts, LedgerBalances balances, LedgerService ledger) {
        this.accounts = accounts;
        this.balances = balances;
        this.ledger = ledger;
    }
    @Transactional
    public UUID hold(UUID orderId, AccountId available, AccountId held, BigDecimal amount) {
        if(amount.signum() <= 0) {
            throw new IllegalArgumentException("Amount must be positive: " + amount);
        }
        var availableAccount = accounts.lock(available);

        var availableBalance = balances.balanceOf(available);
        if (availableBalance.compareTo(amount) < 0) {
            throw new InsufficientFundsException(available, amount);
        }
        var entry = new JournalEntry(List.of(
                new Posting(available, availableAccount.asset(), amount.negate()),
                new Posting(held, availableAccount.asset(), amount)
        ));
        return ledger.post(entry, orderId);
    }}
