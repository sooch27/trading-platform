package com.trading.orderservice.domain;

import java.security.SecureRandom;
import java.util.Objects;
import java.util.UUID;

public record OrderId(UUID value) {

    private static final SecureRandom RANDOM = new SecureRandom();

    public OrderId {
        Objects.requireNonNull(value, "OrderId cannot be null");
        if (value.getMostSignificantBits() == 0 && value.getLeastSignificantBits() == 0) {
            throw new IllegalArgumentException("OrderId cannot be the nil UUID");
        }
    }

    /** New time-ordered (UUIDv7) id: 48-bit unix millis, then random bits. Keeps B-tree inserts mostly append-only. */
    public static OrderId newId() {
        long millis = System.currentTimeMillis();
        long msb = (millis << 16) | 0x7000L | (RANDOM.nextLong() & 0x0FFFL);
        long lsb = (RANDOM.nextLong() & 0x3FFF_FFFF_FFFF_FFFFL) | 0x8000_0000_0000_0000L;
        return new OrderId(new UUID(msb, lsb));
    }
}
