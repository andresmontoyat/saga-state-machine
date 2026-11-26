package com.example.saga.orchestration;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Behaves like a table with a version column: a stale write is refused, not silently applied. */
public final class InMemorySagaRepository implements SagaRepository {

    private final Map<UUID, SagaInstance> rows = new HashMap<>();

    @Override
    public Optional<SagaInstance> find(UUID sagaId) {
        return Optional.ofNullable(rows.get(sagaId));
    }

    @Override
    public void save(SagaInstance instance) {
        long expected = instance.version() - 1;
        var current = rows.get(instance.id());
        if (current != null && current.version() != expected) {
            throw new ConcurrentSagaUpdateException(instance.id(), expected, current.version());
        }
        rows.put(instance.id(), instance);
    }

    @Override
    public List<SagaInstance> findWaitingSince(Instant before) {
        return rows.values().stream()
                .filter(saga -> !saga.state().isTerminal() && saga.updatedAt().isBefore(before))
                .toList();
    }
}
