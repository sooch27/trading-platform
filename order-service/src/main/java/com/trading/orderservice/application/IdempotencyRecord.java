package com.trading.orderservice.application;

import com.trading.orderservice.domain.AccountId;
import com.trading.orderservice.domain.OrderId;

/** What was stored for one (account, idempotency key): enough to replay the first response. */
public record IdempotencyRecord(
        AccountId accountId,
        String key,
        String requestHash,
        OrderId orderId,
        int responseStatus,
        String responseBody) {
}
