package com.example.saga.orchestration;

import java.util.UUID;

/** What a participant answers, plus the timeout the orchestrator raises when an answer never arrives. */
public sealed interface Reply {

    UUID sagaId();

    record CreditReserved(UUID sagaId) implements Reply {}

    record CreditRejected(UUID sagaId) implements Reply {}

    record StockReserved(UUID sagaId) implements Reply {}

    record StockRejected(UUID sagaId) implements Reply {}

    record OrderApproved(UUID sagaId) implements Reply {}

    record CreditReleased(UUID sagaId) implements Reply {}

    record OrderRejected(UUID sagaId) implements Reply {}

    /** Not sent by any participant: the orchestrator's own sweep produces it when a reply never came. */
    record TimedOut(UUID sagaId) implements Reply {}
}
