package com.trading.orderservice.domain;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Test;

// customer cannot own a fees account
public class LedgerAccountTest {
    @Test 
    void rejectsCustomerOwnedFeesAccount() {
        var id = new AccountId(UUID.randomUUID());
        var owner = new CustomerOwner(UUID.randomUUID());
        var usd = new Asset("USD", 2);
        
        assertThatThrownBy(() -> new LedgerAccount(id, owner, usd, AccountPurpose.FEES))
                .isInstanceOf(IllegalArgumentException.class);

    }

    @Test
    void rejectsCustomerOwnedExchangeClearingAccount() {
        // Arrange
        var id = new AccountId(UUID.randomUUID());
        var owner = new CustomerOwner(UUID.randomUUID());
        var usd = new Asset("USD", 2);

        // Act and assert
        assertThatThrownBy(() ->
                new LedgerAccount(id, owner, usd, AccountPurpose.EXCHANGE_CLEARING))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void acceptsCustomerAvailableAccount() {
        // arrange
        var id = new AccountId(UUID.randomUUID());
        var owner = new CustomerOwner(UUID.randomUUID());
        var usd = new Asset("USD", 2);

        // act 
        var account = new LedgerAccount(id, owner, usd, AccountPurpose.AVAILABLE);

        // assert
        assertThat(account.owner()).isEqualTo(owner);
        assertThat(account.purpose()).isEqualTo(AccountPurpose.AVAILABLE);

}

    @Test
    void rejectsNullAccountId() {
        var owner = new CustomerOwner(UUID.randomUUID());
        var usd = new Asset("USD", 2);

        assertThatThrownBy(() -> new LedgerAccount(null, owner, usd, AccountPurpose.AVAILABLE))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void rejectsNullAccountOwner() {
        var id = new AccountId(UUID.randomUUID());
        var usd = new Asset("USD", 2);

        assertThatThrownBy(() -> new LedgerAccount(id, null, usd, AccountPurpose.AVAILABLE))
                .isInstanceOf(NullPointerException.class);
    }
    
    @Test
    void rejectsNullAsset() {
        var id = new AccountId(UUID.randomUUID());
        var owner = new CustomerOwner(UUID.randomUUID());

        assertThatThrownBy(() -> new LedgerAccount(id, owner, null, AccountPurpose.AVAILABLE))
                .isInstanceOf(NullPointerException.class);
    }
    
    @Test
    void rejectsNullAccountPurpose() {
        var id = new AccountId(UUID.randomUUID());
        var owner = new CustomerOwner(UUID.randomUUID());
        var usd = new Asset("USD", 2);

        assertThatThrownBy(() -> new LedgerAccount(id, owner, usd, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void rejectsSystemOwnedHeldAccount() {
            // Arrange
        var id = new AccountId(UUID.randomUUID());
        var owner = SystemOwner.INSTANCE;
        var usd = new Asset("USD", 2);

        // Act and assert
        assertThatThrownBy(() ->
                new LedgerAccount(id, owner, usd, AccountPurpose.HELD))
                .isInstanceOf(IllegalArgumentException.class);
        }


    // system owner tests
    @Test
    void rejectsSystemAvailableAccount() {
        var id = new AccountId(UUID.randomUUID());
        var usd = new Asset("USD", 2);

        assertThatThrownBy(() ->
                new LedgerAccount(id, SystemOwner.INSTANCE, usd, AccountPurpose.AVAILABLE))
                .isInstanceOf(IllegalArgumentException.class);
    }
    @Test
    void acceptsSystemClearingAccount() {
        // Arrange
        var id = new AccountId(UUID.randomUUID());
        var owner = SystemOwner.INSTANCE;
        var usd = new Asset("USD", 2);

        // Act
        var account = new LedgerAccount(id, owner, usd, AccountPurpose.EXCHANGE_CLEARING);

        // Assert
        assertThat(account.owner()).isEqualTo(owner);
        assertThat(account.purpose()).isEqualTo(AccountPurpose.EXCHANGE_CLEARING);
    }
    @Test
    void acceptsCustomerHeldAccount() {
        var id = new AccountId(UUID.randomUUID());
        var owner = new CustomerOwner(UUID.randomUUID());
        var usd = new Asset("USD", 2);

        var account = new LedgerAccount(id, owner, usd, AccountPurpose.HELD);

        assertThat(account.purpose()).isEqualTo(AccountPurpose.HELD);
    }

    @Test
    void acceptsSystemFeesAccount() {
        var id = new AccountId(UUID.randomUUID());
        var usd = new Asset("USD", 2);

        var account = new LedgerAccount(id, SystemOwner.INSTANCE, usd, AccountPurpose.FEES);

        assertThat(account.purpose()).isEqualTo(AccountPurpose.FEES);
    }

    
}
