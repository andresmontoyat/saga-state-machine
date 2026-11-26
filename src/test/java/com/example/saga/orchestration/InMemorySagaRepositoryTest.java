package com.example.saga.orchestration;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.saga.shared.OrderRequest;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class InMemorySagaRepositoryTest {

    private static final Instant NOW = Instant.parse("2026-11-26T10:00:00Z");
    private static final OrderRequest ORDER = new OrderRequest("order-1", "customer-1", "sku-1", 1, 10);

    @Test
    void should_refuse_a_stale_write_when_another_reply_moved_the_saga_first() {
        var sagas = new InMemorySagaRepository();
        var started = SagaInstance.start(UUID.randomUUID(), ORDER, NOW);
        sagas.save(started);
        sagas.save(started.moveTo(CreateOrderSagaState.RESERVING_STOCK, NOW));

        var stale = started.moveTo(CreateOrderSagaState.REJECTING_ORDER, NOW);

        assertThatThrownBy(() -> sagas.save(stale)).isInstanceOf(ConcurrentSagaUpdateException.class);
    }
}
