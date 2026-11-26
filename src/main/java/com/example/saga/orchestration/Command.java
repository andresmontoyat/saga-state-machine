package com.example.saga.orchestration;

import java.util.UUID;

/** What the orchestrator asks a participant to do. Every command carries the saga id to reply to. */
public sealed interface Command {

    UUID sagaId();

    record ReserveCredit(UUID sagaId, String orderId, String customerId, long amount) implements Command {}

    record ReserveStock(UUID sagaId, String orderId, String sku, int quantity) implements Command {}

    record ApproveOrder(UUID sagaId, String orderId) implements Command {}

    /** Compensation for ReserveCredit. */
    record ReleaseCredit(UUID sagaId, String orderId, String customerId) implements Command {}

    /** Ends the saga on the failure path. */
    record RejectOrder(UUID sagaId, String orderId) implements Command {}
}
