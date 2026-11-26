package com.example.saga.orchestration;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.saga.orchestration.Command.ApproveOrder;
import com.example.saga.orchestration.Command.RejectOrder;
import com.example.saga.orchestration.Command.ReleaseCredit;
import com.example.saga.orchestration.Command.ReserveCredit;
import com.example.saga.orchestration.Command.ReserveStock;
import com.example.saga.orchestration.Reply.CreditReserved;
import com.example.saga.participants.CustomerCredit;
import com.example.saga.participants.Inventory;
import com.example.saga.participants.Orders;
import com.example.saga.shared.MessageBus;
import com.example.saga.shared.OrderRequest;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CreateOrderSagaTest {

    private static final UUID SAGA_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final OrderRequest ORDER = new OrderRequest("order-1", "customer-1", "sku-1", 2, 300);

    private final MutableClock clock = new MutableClock(Instant.parse("2026-11-26T10:00:00Z"));
    private MessageBus bus;
    private CustomerCredit credit;
    private Inventory inventory;
    private Orders orders;
    private InMemorySagaRepository sagas;
    private CreateOrderSaga saga;

    @BeforeEach
    void setUp() {
        bus = new MessageBus();
        credit = new CustomerCredit(1_000);
        inventory = new Inventory().stock("sku-1", 5);
        orders = new Orders();
        sagas = new InMemorySagaRepository();
        OrchestratedParticipants.wire(bus, credit, inventory, orders);
        saga = new CreateOrderSaga(new CreateOrderSagaDefinition(), sagas, orders, bus, () -> SAGA_ID, clock).listen();
    }

    @Test
    void should_approve_the_order_when_credit_and_stock_are_reserved() {
        saga.start(ORDER);

        assertThat(orders.statusOf("order-1")).contains(Orders.Status.APPROVED);
        assertThat(stateOf(SAGA_ID)).isEqualTo(CreateOrderSagaState.APPROVED);
        assertThat(commandsSent()).containsExactly(ReserveCredit.class, ReserveStock.class, ApproveOrder.class);
    }

    @Test
    void should_reject_without_touching_stock_when_credit_is_rejected() {
        credit = new CustomerCredit(100);
        rewire();

        saga.start(ORDER);

        assertThat(orders.statusOf("order-1")).contains(Orders.Status.REJECTED);
        assertThat(commandsSent()).containsExactly(ReserveCredit.class, RejectOrder.class);
        assertThat(inventory.available("sku-1")).isEqualTo(5);
    }

    @Test
    void should_release_the_credit_before_rejecting_when_stock_is_rejected() {
        inventory = new Inventory().stock("sku-1", 1);
        rewire();

        saga.start(ORDER);

        assertThat(commandsSent()).containsExactly(
                ReserveCredit.class, ReserveStock.class, ReleaseCredit.class, RejectOrder.class);
        assertThat(credit.available()).isEqualTo(1_000);
        assertThat(orders.statusOf("order-1")).contains(Orders.Status.REJECTED);
        assertThat(stateOf(SAGA_ID)).isEqualTo(CreateOrderSagaState.REJECTED);
    }

    @Test
    void should_ignore_a_duplicated_reply_instead_of_advancing_twice() {
        saga.start(ORDER);

        saga.on(new CreditReserved(SAGA_ID));

        assertThat(saga.ignored()).containsExactly(new CreditReserved(SAGA_ID));
        assertThat(commandsSent()).containsExactly(ReserveCredit.class, ReserveStock.class, ApproveOrder.class);
    }

    @Test
    void should_ignore_a_reply_for_a_saga_it_does_not_know() {
        var stranger = new CreditReserved(UUID.randomUUID());

        saga.on(stranger);

        assertThat(saga.ignored()).containsExactly(stranger);
        assertThat(bus.published()).isEmpty();
    }

    @Test
    void should_keep_the_saga_state_in_the_repository_after_every_step() {
        saga.start(ORDER);

        var stored = sagas.find(SAGA_ID).orElseThrow();
        assertThat(stored.state()).isEqualTo(CreateOrderSagaState.APPROVED);
        assertThat(stored.version()).isEqualTo(3);
    }

    private void rewire() {
        bus = new MessageBus();
        orders = new Orders();
        sagas = new InMemorySagaRepository();
        OrchestratedParticipants.wire(bus, credit, inventory, orders);
        saga = new CreateOrderSaga(new CreateOrderSagaDefinition(), sagas, orders, bus, () -> SAGA_ID, clock).listen();
    }

    private CreateOrderSagaState stateOf(UUID sagaId) {
        return sagas.find(sagaId).orElseThrow().state();
    }

    private List<Class<?>> commandsSent() {
        return bus.published().stream()
                .filter(Command.class::isInstance)
                .<Class<?>>map(Object::getClass)
                .toList();
    }
}
