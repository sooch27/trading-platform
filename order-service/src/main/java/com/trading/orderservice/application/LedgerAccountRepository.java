package com.trading.orderservice.application;

import java.util.Map;
import java.util.Set;

import com.trading.orderservice.domain.AccountId;
import com.trading.orderservice.domain.LedgerAccount;

public interface LedgerAccountRepository {

    // returns the accounts that exist -- unknown ids are elft out of the map

    Map<AccountId, LedgerAccount> findByIds(Set<AccountId> ids);

    //locks the account row until surrounding transaction ends. must be called inside one
    LedgerAccount lock(AccountId id);
}
