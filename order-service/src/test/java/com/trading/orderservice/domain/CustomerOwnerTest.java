package com.trading.orderservice.domain;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Test;

class CustomerOwnerTest {
    @Test
    void rejectsMissingCustomerId() {
        assertThatThrownBy(() -> new CustomerOwner(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void rejectsMissingAccountOwner() {
        var id = new AccountId(UUID.randomUUID());
        var usd = new Asset("USD", 2);

        assertThatThrownBy(() ->
                new LedgerAccount(id, null, usd, AccountPurpose.AVAILABLE))
                .isInstanceOf(NullPointerException.class);
    }
}