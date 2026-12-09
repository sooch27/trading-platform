package com.trading.orderservice.application;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Test;

import com.trading.orderservice.domain.AccountId;
import com.trading.orderservice.domain.AccountPurpose;
import com.trading.orderservice.domain.Asset;
import com.trading.orderservice.domain.CustomerOwner;
import com.trading.orderservice.domain.JournalEntry;
import com.trading.orderservice.domain.LedgerAccount;
import com.trading.orderservice.domain.Posting;

public class LedgerServiceTest {

   private static final Asset USD = new Asset("USD", 2);
   
   private final UUID storedId = UUID.randomUUID();
   private final List<JournalEntry> appended = new ArrayList<>();

   private final JournalEntryRepository entries = entry -> {
    appended.add(entry);
    return storedId;
   };

   @Test
   void rejectUnknownAccountWithoutAppending() {
    var known = account();
    var missing = new AccountId(UUID.randomUUID());
    var service = serviceKnowing(known);

    assertThatThrownBy(() -> service.post(transfer(known.id(), missing)))
        .isInstanceOf(IllegalArgumentException.class);
        
    assertThat(appended).isEmpty();
   }

   @Test
   void appendsValidEntryAndReturnsItsId() {
    var from = account();
    var to = account();
    var entry = transfer(from.id(), to.id());

    var id = serviceKnowing(from, to).post(entry);

    assertThat(id).isEqualTo(storedId);
    assertThat(appended).containsExactly(entry);
   }


   private LedgerService serviceKnowing(LedgerAccount... known) {
    LedgerAccountRepository accounts = ids -> Arrays.stream(known)
        .filter(account -> ids.contains(account.id()))
        .collect(Collectors.toMap(LedgerAccount::id, Function.identity()));
    return new LedgerService(accounts, entries);
   }

    private static LedgerAccount account() {
        return new LedgerAccount(
                new AccountId(UUID.randomUUID()),
                new CustomerOwner(UUID.randomUUID()),
                USD,
                AccountPurpose.AVAILABLE);
    }

    private static JournalEntry transfer(AccountId from, AccountId to) {
        return new JournalEntry(List.of(
                new Posting(from, USD, new BigDecimal("-100.00")),
                new Posting(to, USD, new BigDecimal("100.00"))));
    }

}
