package com.trading.orderservice.domain;

public record LedgerAccount(
    AccountId id,
    AccountOwner owner,
    Asset asset,
    AccountPurpose purpose
) {
    public LedgerAccount {

        if (id == null) {
            throw new NullPointerException("Account ID cannot be null");
        }
        if (owner == null) {
            throw new NullPointerException("Account owner cannot be null");
        }
        if (asset == null) {
            throw new NullPointerException("Asset cannot be null");
        }
        if (purpose == null) {
            throw new NullPointerException("Account purpose cannot be null");
        }
        if (owner instanceof CustomerOwner && purpose == AccountPurpose.FEES) {
            throw new IllegalArgumentException("Customer owners cannot have fees as account purpose");
        }
        if (owner instanceof CustomerOwner && purpose == AccountPurpose.EXCHANGE_CLEARING) {
            throw new IllegalArgumentException("Customer owners cannot have exchange clearing as account purpose");
        }
        if (owner instanceof SystemOwner && purpose == AccountPurpose.HELD) {
            throw new IllegalArgumentException("System owners cannot have held as account purpose");
        }
        if (owner instanceof SystemOwner && purpose == AccountPurpose.AVAILABLE) {
            throw new IllegalArgumentException("System owners cannot have available as account purpose");
        }

    }

}
