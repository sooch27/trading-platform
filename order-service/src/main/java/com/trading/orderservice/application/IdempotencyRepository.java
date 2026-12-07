package com.trading.orderservice.application;

import com.trading.orderservice.domain.AccountId;
import java.util.Optional;

public interface IdempotencyRepository {

    void save(IdempotencyRecord record);

    Optional<IdempotencyRecord> find(AccountId accountId, String key);
}
