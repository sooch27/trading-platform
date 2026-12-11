package com.trading.orderservice.adapters.persistence;

import java.math.BigDecimal;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.trading.orderservice.application.AccountNotFoundException;
import com.trading.orderservice.application.LedgerBalances;
import com.trading.orderservice.domain.AccountId;
import com.trading.orderservice.domain.Asset;


@Repository
class JdbcLedgerBalances implements LedgerBalances {

    private final JdbcClient jdbc;

    JdbcLedgerBalances(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public BigDecimal balanceOf(AccountId id) {
        return jdbc.sql("""
                SELECT a.asset, COALESCE(SUM(p.amount), 0) AS balance
                FROM ledger_account a
                LEFT JOIN posting p ON p.account_id = a.id
                WHERE a.id = ?
                GROUP BY a.asset
                """)
                .param(id.value())
                .query((rs, rowNum) -> {
                    var asset = Asset.of(rs.getString("asset"));
                    return rs.getBigDecimal("balance").setScale(asset.scale());
                })
                .optional()
                .orElseThrow(() -> new AccountNotFoundException(id));
    }
}
