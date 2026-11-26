package com.example.saga.orchestration;

import com.example.saga.orchestration.Reply.TimedOut;
import com.example.saga.participants.Orders;
import com.example.saga.shared.MessageBus;
import com.example.saga.shared.OrderRequest;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * The orchestrator. It does three things and nothing else: load the saga, ask the definition
 * where a reply leads, and send the command of the state it lands in. Every decision lives in
 * {@link CreateOrderSagaDefinition}.
 *
 * <p>In production, saving the new state and sending the command must be atomic (an outbox in
 * the same transaction). Here the bus is in memory, so the order is simply: save, then send.
 */
public final class CreateOrderSaga {

    private final CreateOrderSagaDefinition definition;
    private final SagaRepository sagas;
    private final Orders orders;
    private final MessageBus bus;
    private final Supplier<UUID> ids;
    private final Clock clock;
    private final List<Reply> ignored = new ArrayList<>();

    public CreateOrderSaga(CreateOrderSagaDefinition definition, SagaRepository sagas, Orders orders,
                           MessageBus bus, Supplier<UUID> ids, Clock clock) {
        this.definition = definition;
        this.sagas = sagas;
        this.orders = orders;
        this.bus = bus;
        this.ids = ids;
        this.clock = clock;
    }

    /** Subscribes the orchestrator to every reply type it knows how to handle. */
    public CreateOrderSaga listen() {
        for (var reply : Reply.class.getPermittedSubclasses()) {
            bus.subscribe(reply, message -> on((Reply) message));
        }
        return this;
    }

    /** The order is created PENDING locally; the saga decides whether it ends APPROVED or REJECTED. */
    public UUID start(OrderRequest order) {
        orders.createPending(order.orderId());
        var saga = SagaInstance.start(ids.get(), order, clock.instant());
        sagas.save(saga);
        send(saga);
        return saga.id();
    }

    public void on(Reply reply) {
        sagas.find(reply.sagaId())
                .ifPresentOrElse(saga -> advance(saga, reply), () -> ignored.add(reply));
    }

    /**
     * The sweep that keeps a saga from waiting forever. In production it runs on a schedule, on
     * one replica only (a distributed lock), because every replica that sweeps sends its own
     * compensation. Returns how many sagas it moved.
     */
    public int expireWaitingLongerThan(Duration timeout) {
        var stuck = sagas.findWaitingSince(clock.instant().minus(timeout));
        stuck.forEach(saga -> on(new TimedOut(saga.id())));
        return stuck.size();
    }

    /** Replies that changed nothing: duplicated, late, or for a saga this service does not know. */
    public List<Reply> ignored() {
        return Collections.unmodifiableList(ignored);
    }

    private void advance(SagaInstance saga, Reply reply) {
        definition.next(saga.state(), reply).ifPresentOrElse(next -> enter(saga.moveTo(next, clock.instant())), () -> ignored.add(reply));
    }

    private void enter(SagaInstance saga) {
        sagas.save(saga);
        send(saga);
    }

    private void send(SagaInstance saga) {
        definition.onEnter(saga.state(), saga.id(), saga.order()).ifPresent(bus::publish);
    }
}
