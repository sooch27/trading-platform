package com.trading.orderservice.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrderIdTest {

    @Test
    void rejectsNull() {
        assertThatThrownBy(() -> new OrderId(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void rejectsNilUuid() {
        assertThatThrownBy(() -> new OrderId(new UUID(0, 0)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nil");
    }

    @Test
    void acceptsAnyOtherUuid() {
        UUID uuid = UUID.randomUUID();

        assertThat(new OrderId(uuid).value()).isEqualTo(uuid);
    }

    @Test
    void newIdIsAVersion7Uuid() {
        UUID uuid = OrderId.newId().value();

        assertThat(uuid.version()).isEqualTo(7);
        assertThat(uuid.variant()).isEqualTo(2);
    }

    @Test
    void newIdEmbedsTheCurrentTimeInItsFirst48Bits() {
        long before = System.currentTimeMillis();
        UUID uuid = OrderId.newId().value();
        long after = System.currentTimeMillis();

        long embeddedMillis = uuid.getMostSignificantBits() >>> 16;

        assertThat(embeddedMillis).isBetween(before, after);
    }

    @Test
    void newIdsAreUnique() {
        assertThat(OrderId.newId()).isNotEqualTo(OrderId.newId());
    }
}
