package com.trading.orderservice.adapters.persistence;

import com.trading.orderservice.application.DuplicateOrderException;
import com.trading.orderservice.application.OptimisticLockException;
import com.trading.orderservice.application.OrderRepository;
import com.trading.orderservice.application.Versioned;
import com.trading.orderservice.domain.AccountId;
import com.trading.orderservice.domain.Order;
import com.trading.orderservice.domain.OrderId;
import com.trading.orderservice.domain.OrderStatus;
import com.trading.orderservice.domain.Side;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcOrderRepository implements OrderRepository {

    private final JdbcClient jdbc;

    JdbcOrderRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void insert(Order o) {
        try {
            jdbc.sql("""
                    INSERT INTO orders (id, account_id, symbol, side, quantity, limit_price, filled_quantity, status)
                    VALUES (:id, :accountId, :symbol, :side, :quantity, :limitPrice, :filled, :status)
                    """)
                    .param("id", o.id().value())
                    .param("accountId", o.accountId().value())
                    .param("symbol", o.symbol())
                    .param("side", o.side().name())
                    .param("quantity", o.quantity())
                    .param("limitPrice", o.limitPrice())
                    .param("filled", o.filledQuantity())
                    .param("status", o.status().name())
                    .update();
        } catch (DuplicateKeyException e) {
            // The primary key is the only unique constraint on orders.
            throw new DuplicateOrderException("order " + o.id().value() + " already exists", e);
        }
    }

    @Override
    public Optional<Versioned<Order>> find(OrderId id) {
        return jdbc.sql("""
                SELECT id, account_id, symbol, side, quantity, limit_price, filled_quantity, status, version
                FROM orders WHERE id = :id
                """)
                .param("id", id.value())
                .query(JdbcOrderRepository::map)
                .optional();
    }

    @Override
    public Versioned<Order> update(Versioned<Order> current, Order next) {
        int rows = jdbc.sql("""
                UPDATE orders
                SET status = :status, filled_quantity = :filled, version = version + 1, updated_at = now()
                WHERE id = :id AND version = :version
                """)
                .param("status", next.status().name())
                .param("filled", next.filledQuantity())
                .param("id", next.id().value())
                .param("version", current.version())
                .update();
        if (rows == 0) {
            throw new OptimisticLockException(
                    "order " + next.id().value() + " not at version " + current.version());
        }
        return new Versioned<>(next, current.version() + 1);
    }

    private static Versioned<Order> map(ResultSet rs, int rowNum) throws SQLException {
        Order order = new Order(
                new OrderId(rs.getObject("id", UUID.class)),
                new AccountId(rs.getObject("account_id", UUID.class)),
                rs.getString("symbol"),
                Side.valueOf(rs.getString("side")),
                rs.getBigDecimal("quantity"),
                rs.getBigDecimal("limit_price"),
                rs.getBigDecimal("filled_quantity"),
                OrderStatus.valueOf(rs.getString("status")));
        return new Versioned<>(order, rs.getLong("version"));
    }
}
