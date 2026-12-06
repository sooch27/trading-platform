package com.trading.orderservice.domain;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Test;


public class AccountIdTest {

    @Test
    void rejectsNullAccountId() {
        assertThatThrownBy(() -> new AccountId(null))
                .isInstanceOf(NullPointerException.class);
    }
}
