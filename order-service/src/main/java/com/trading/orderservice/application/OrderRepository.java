package com.trading.orderservice.application;

import com.trading.orderservice.domain.Order;
import com.trading.orderservice.domain.OrderId;
import java.util.Optional;

public interface OrderRepository {

    /** Stores a new order at version 0. Throws {@link DuplicateOrderException} if the id exists. */
    void insert(Order order);

    Optional<Versioned<Order>> find(OrderId id);

    /**
     * Replaces the stored order if it is still at {@code current.version()}.
     *
     * @return {@code next} at the incremented version
     * @throws OptimisticLockException if the stored version differs or the order does not exist
     */
    Versioned<Order> update(Versioned<Order> current, Order next);
}
