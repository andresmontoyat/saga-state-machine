package com.example.saga.orchestration;

import java.util.UUID;

/** Two replies for the same saga were processed at once and this one lost the race. */
public final class ConcurrentSagaUpdateException extends RuntimeException {

    public ConcurrentSagaUpdateException(UUID sagaId, long expected, long actual) {
        super("saga %s was at version %d, expected %d".formatted(sagaId, actual, expected));
    }
}
