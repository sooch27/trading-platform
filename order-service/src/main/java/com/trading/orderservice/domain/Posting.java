package com.trading.orderservice.domain;

import java.math.BigDecimal;

public record Posting(AccountId account, Asset asset, BigDecimal amount) {

    // Ensures that the amount is not null and has the correct scale for the asset
    public Posting {
        if (account == null) throw new NullPointerException("account is required");
        if (asset == null) throw new NullPointerException("asset is required");
        if (amount == null) throw new NullPointerException("amount is required");
        if (amount.scale() > asset.scale()) throw new IllegalArgumentException("amount has too many decimal places");
        amount = amount.setScale(asset.scale());
    }

    // Returns the amount as a BigDecimal with the correct scale for the asset
    public BigDecimal amount() {
        return amount;
    }
    
}
