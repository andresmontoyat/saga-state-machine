package com.example.saga.orchestration;

import com.example.saga.shared.OrderRequest;
import java.time.Instant;
import java.util.UUID;

/**
 * One running saga, as it would be stored in a table: its id, the data it needs, the current
 * state, when it last moved and a version for optimistic locking. Immutable: moving on returns
 * a new instance.
 */
public record SagaInstance(UUID id, OrderRequest order, CreateOrderSagaState state, Instant updatedAt, long version) {

    public static SagaInstance start(UUID id, OrderRequest order, Instant now) {
        return new SagaInstance(id, order, CreateOrderSagaDefinition.INITIAL, now, 0);
    }

    public SagaInstance moveTo(CreateOrderSagaState next, Instant now) {
        return new SagaInstance(id, order, next, now, version + 1);
    }
}
