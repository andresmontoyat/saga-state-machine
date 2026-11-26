package com.example.saga.orchestration;

/**
 * Each state is named after what the saga is waiting for. Being in RESERVING_STOCK means
 * "ReserveStock was sent and no answer has arrived yet", which is exactly what you want to
 * read in a table when a saga is stuck.
 */
public enum CreateOrderSagaState {
    RESERVING_CREDIT,
    RESERVING_STOCK,
    APPROVING_ORDER,
    RELEASING_CREDIT,
    REJECTING_ORDER,
    APPROVED,
    REJECTED;

    public boolean isTerminal() {
        return this == APPROVED || this == REJECTED;
    }

    public boolean isCompensating() {
        return this == RELEASING_CREDIT;
    }
}
