package com.trading.orderservice.domain;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Test;

public class AssetTest {

    @Test
    void rejectsConflictingUsdScale() {
        assertThatThrownBy(() -> new Asset("USD", 3))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // Test that creating a valid USD asset with scale 2 does not throw an exception
    @Test
    void acceptsValidUsdScale() {
        new Asset("USD", 2);
    }

    // test that bitcoin scale 8 is accepted
    @Test
    void acceptsBitcoinScale() {
        new Asset("BTC", 8);
    }

    // test that bitcoin scale other than 8 is rejected
    @Test
    void rejectsConflictingBitcoinScale() {
        assertThatThrownBy(() -> new Asset("BTC", 7))
                .isInstanceOf(IllegalArgumentException.class);
    }
    // test that unsupported asset code is rejected
    @Test
    void rejectsUnsupportedAssetCode() {
        assertThatThrownBy(() -> new Asset("ETH", 18))
                .isInstanceOf(IllegalArgumentException.class);
    }
    // eur scale 2 is accepted
    @Test
    void acceptsEurScale() {
        new Asset("EUR", 2);
    }
    // test that eur scale other than 2 is rejected
    @Test
    void rejectsConflictingEurScale() {
        assertThatThrownBy(() -> new Asset("EUR", 3))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // null asset code is rejected
    @Test
    void rejectsNullAssetCode() {
        assertThatThrownBy(() -> new Asset(null, 2))
                .isInstanceOf(NullPointerException.class);
    }
}
