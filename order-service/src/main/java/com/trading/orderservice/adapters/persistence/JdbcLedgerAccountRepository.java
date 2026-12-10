package com.trading.orderservice.adapters.persistence;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.trading.orderservice.application.AccountNotFoundException;
import com.trading.orderservice.application.LedgerAccountRepository;
import com.trading.orderservice.domain.AccountId;
import com.trading.orderservice.domain.AccountOwner;
import com.trading.orderservice.domain.AccountPurpose;
import com.trading.orderservice.domain.Asset;
import com.trading.orderservice.domain.CustomerOwner;
import com.trading.orderservice.domain.LedgerAccount;
import com.trading.orderservice.domain.SystemOwner;

@Repository
public class JdbcLedgerAccountRepository implements LedgerAccountRepository {

    private final JdbcClient jdbc;

    JdbcLedgerAccountRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }
    @Override
    public Map<AccountId, LedgerAccount> findByIds(Set<AccountId> ids) {

        // no ids: return an empty map without querying
        if (ids.isEmpty()) {
            return Map.of();
        }
        // unwrap each accountid into its uuid
        var uuids = ids.stream().map(AccountId::value).toList();
        // select the five columns for those ids
        return jdbc.sql("""
        SELECT id, owner_type, customer_id, asset, purpose 
        FROM ledger_account 
        WHERE id IN (:ids)
        """)
        .param("ids", uuids)
        .query(JdbcLedgerAccountRepository::toAccount)
        .list()
        .stream()
        .collect(Collectors.toMap(LedgerAccount::id, Function.identity()));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public LedgerAccount lock(AccountId id) {
        return jdbc.sql("""
                SELECT id, owner_type, customer_id, asset, purpose
                FROM ledger_account
                WHERE id = ?
                FOR NO KEY UPDATE
                """)
                .param(id.value())
                .query(JdbcLedgerAccountRepository::toAccount)
                .optional()
                .orElseThrow(() -> new AccountNotFoundException(id));
    }
    private static LedgerAccount toAccount(ResultSet rs, int rowNum) throws SQLException {
        var ownerType = rs.getString("owner_type");

        AccountOwner owner = switch (ownerType) {
            case "CUSTOMER" -> new CustomerOwner(rs.getObject("customer_id", UUID.class));
            case "SYSTEM" -> SystemOwner.INSTANCE;
            default -> throw new IllegalStateException("Unknown owner type: " + ownerType);
        };

        return new LedgerAccount(
                new AccountId(rs.getObject("id", UUID.class)),
                owner,
                Asset.of(rs.getString("asset")),
                AccountPurpose.valueOf(rs.getString("purpose")));
}
}
