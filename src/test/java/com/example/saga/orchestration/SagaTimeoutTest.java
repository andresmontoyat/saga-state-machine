package com.example.saga.orchestration;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.saga.orchestration.Command.RejectOrder;
import com.example.saga.orchestration.Command.ReleaseCredit;
import com.example.saga.orchestration.Command.ReserveCredit;
import com.example.saga.orchestration.Command.ReserveStock;
import com.example.saga.orchestration.Reply.CreditReleased;
import com.example.saga.orchestration.Reply.CreditReserved;
import com.example.saga.orchestration.Reply.OrderRejected;
import com.example.saga.participants.Orders;
import com.example.saga.shared.MessageBus;
import com.example.saga.shared.OrderRequest;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * No participant is wired here: commands go out and nobody answers, which is exactly the
 * situation a timeout exists for. Replies are fed by hand to play the late participant.
 */
class SagaTimeoutTest {

    private static final UUID SAGA_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final OrderRequest ORDER = new OrderRequest("order-2", "customer-1", "sku-1", 1, 100);
    private static final Duration TIMEOUT = Duration.ofMinutes(15);

    private final MutableClock clock = new MutableClock(Instant.parse("2026-11-26T10:00:00Z"));
    private final MessageBus bus = new MessageBus();
    private final InMemorySagaRepository sagas = new InMemorySagaRepository();
    private CreateOrderSaga saga;

    @BeforeEach
    void setUp() {
        saga = new CreateOrderSaga(new CreateOrderSagaDefinition(), sagas, new Orders(), bus, () -> SAGA_ID, clock).listen();
        saga.start(ORDER);
    }

    @Test
    void should_leave_a_waiting_saga_alone_before_the_timeout() {
        clock.advance(TIMEOUT.minusSeconds(1));

        assertThat(saga.expireWaitingLongerThan(TIMEOUT)).isZero();
        assertThat(stateOf()).isEqualTo(CreateOrderSagaState.RESERVING_CREDIT);
    }

    @Test
    void should_compensate_the_credit_when_the_stock_reply_never_arrives() {
        saga.on(new CreditReserved(SAGA_ID));
        clock.advance(TIMEOUT.plusSeconds(1));

        assertThat(saga.expireWaitingLongerThan(TIMEOUT)).isEqualTo(1);
        assertThat(commandsSent()).containsExactly(ReserveCredit.class, ReserveStock.class, ReleaseCredit.class);
        assertThat(stateOf()).isEqualTo(CreateOrderSagaState.RELEASING_CREDIT);
    }

    @Test
    void should_release_the_credit_even_when_the_credit_reply_was_only_late() {
        clock.advance(TIMEOUT.plusSeconds(1));
        saga.expireWaitingLongerThan(TIMEOUT);

        saga.on(new CreditReserved(SAGA_ID));
        saga.on(new CreditReleased(SAGA_ID));
        saga.on(new OrderRejected(SAGA_ID));

        assertThat(saga.ignored()).containsExactly(new CreditReserved(SAGA_ID));
        assertThat(commandsSent()).containsExactly(ReserveCredit.class, ReleaseCredit.class, RejectOrder.class);
        assertThat(stateOf()).isEqualTo(CreateOrderSagaState.REJECTED);
    }

    @Test
    void should_send_the_compensation_again_when_its_reply_never_arrives() {
        clock.advance(TIMEOUT.plusSeconds(1));
        saga.expireWaitingLongerThan(TIMEOUT);
        clock.advance(TIMEOUT.plusSeconds(1));

        saga.expireWaitingLongerThan(TIMEOUT);

        assertThat(commandsSent()).containsExactly(ReserveCredit.class, ReleaseCredit.class, ReleaseCredit.class);
        assertThat(stateOf()).isEqualTo(CreateOrderSagaState.RELEASING_CREDIT);
    }

    @Test
    void should_never_expire_a_finished_saga() {
        saga.on(new Reply.CreditRejected(SAGA_ID));
        saga.on(new OrderRejected(SAGA_ID));
        clock.advance(TIMEOUT.multipliedBy(10));

        assertThat(saga.expireWaitingLongerThan(TIMEOUT)).isZero();
    }

    private CreateOrderSagaState stateOf() {
        return sagas.find(SAGA_ID).orElseThrow().state();
    }

    private List<Class<?>> commandsSent() {
        return bus.published().stream().filter(Command.class::isInstance).<Class<?>>map(Object::getClass).toList();
    }
}
