package com.example.saga.participants;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** The order service's local state. An order starts PENDING and the saga decides how it ends. */
public final class Orders {

    public enum Status { PENDING, APPROVED, REJECTED }

    private final Map<String, Status> statuses = new HashMap<>();

    public void createPending(String orderId) {
        statuses.putIfAbsent(orderId, Status.PENDING);
    }

    /** Idempotent: approving an approved order is a no-op. A rejected order cannot be approved. */
    public void approve(String orderId) {
        statuses.computeIfPresent(orderId, (id, status) -> status == Status.REJECTED ? status : Status.APPROVED);
    }

    /** Idempotent: rejecting a rejected order is a no-op. An approved order cannot be rejected. */
    public void reject(String orderId) {
        statuses.computeIfPresent(orderId, (id, status) -> status == Status.APPROVED ? status : Status.REJECTED);
    }

    public Optional<Status> statusOf(String orderId) {
        return Optional.ofNullable(statuses.get(orderId));
    }
}
