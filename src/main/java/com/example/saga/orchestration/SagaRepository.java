package com.example.saga.orchestration;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Where saga state lives. In production this is a table; the state must survive a restart. */
public interface SagaRepository {

    Optional<SagaInstance> find(UUID sagaId);

    /**
     * Saves the instance if nobody else moved the saga in the meantime.
     *
     * @throws ConcurrentSagaUpdateException when the stored version is not the one this instance came from
     */
    void save(SagaInstance instance);

    /** Sagas that are still waiting for an answer and have not moved since {@code before}. */
    List<SagaInstance> findWaitingSince(Instant before);
}
