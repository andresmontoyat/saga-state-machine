package com.example.saga.participants;

import java.util.HashMap;
import java.util.Map;

/**
 * The customer service's local state: a credit limit and the reservations made against it.
 * Every operation is idempotent per order, because a saga participant must survive retries.
 */
public final class CustomerCredit {

    private final long limit;
    private final Map<String, Long> reservations = new HashMap<>();

    public CustomerCredit(long limit) {
        this.limit = limit;
    }

    /** Returns false when the order would exceed the limit. Reserving the same order twice is a no-op. */
    public boolean reserve(String orderId, long amount) {
        if (reservations.containsKey(orderId)) {
            return true;
        }
        if (used() + amount > limit) {
            return false;
        }
        reservations.put(orderId, amount);
        return true;
    }

    /** Compensation. Releasing an order that holds nothing is a no-op. */
    public void release(String orderId) {
        reservations.remove(orderId);
    }

    public long available() {
        return limit - used();
    }

    private long used() {
        return reservations.values().stream().mapToLong(Long::longValue).sum();
    }
}
