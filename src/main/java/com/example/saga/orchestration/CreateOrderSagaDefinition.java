package com.example.saga.orchestration;

import static com.example.saga.orchestration.CreateOrderSagaState.APPROVED;
import static com.example.saga.orchestration.CreateOrderSagaState.APPROVING_ORDER;
import static com.example.saga.orchestration.CreateOrderSagaState.REJECTED;
import static com.example.saga.orchestration.CreateOrderSagaState.REJECTING_ORDER;
import static com.example.saga.orchestration.CreateOrderSagaState.RELEASING_CREDIT;
import static com.example.saga.orchestration.CreateOrderSagaState.RESERVING_CREDIT;
import static com.example.saga.orchestration.CreateOrderSagaState.RESERVING_STOCK;

import com.example.saga.orchestration.Command.ApproveOrder;
import com.example.saga.orchestration.Command.RejectOrder;
import com.example.saga.orchestration.Command.ReleaseCredit;
import com.example.saga.orchestration.Command.ReserveCredit;
import com.example.saga.orchestration.Command.ReserveStock;
import com.example.saga.orchestration.Reply.CreditRejected;
import com.example.saga.orchestration.Reply.CreditReleased;
import com.example.saga.orchestration.Reply.CreditReserved;
import com.example.saga.orchestration.Reply.OrderApproved;
import com.example.saga.orchestration.Reply.OrderRejected;
import com.example.saga.orchestration.Reply.StockRejected;
import com.example.saga.orchestration.Reply.StockReserved;
import com.example.saga.orchestration.Reply.TimedOut;
import com.example.saga.shared.OrderRequest;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The whole saga in one place: which reply moves which state where, and which command each
 * state sends when the saga enters it. The orchestrator has no other control flow.
 */
public final class CreateOrderSagaDefinition {

    public static final CreateOrderSagaState INITIAL = RESERVING_CREDIT;

    private final Map<CreateOrderSagaState, Map<Class<? extends Reply>, CreateOrderSagaState>> transitions =
            new EnumMap<>(CreateOrderSagaState.class);

    public CreateOrderSagaDefinition() {
        on(RESERVING_CREDIT, CreditReserved.class, RESERVING_STOCK);
        on(RESERVING_CREDIT, CreditRejected.class, REJECTING_ORDER);
        // A timeout while reserving credit does not mean the credit was not reserved: the reply may
        // be late. Releasing is idempotent, so the safe path is to compensate as if it had been.
        on(RESERVING_CREDIT, TimedOut.class, RELEASING_CREDIT);
        on(RESERVING_STOCK, StockReserved.class, APPROVING_ORDER);
        on(RESERVING_STOCK, StockRejected.class, RELEASING_CREDIT);
        on(RESERVING_STOCK, TimedOut.class, RELEASING_CREDIT);
        on(APPROVING_ORDER, OrderApproved.class, APPROVED);
        on(RELEASING_CREDIT, CreditReleased.class, REJECTING_ORDER);
        on(REJECTING_ORDER, OrderRejected.class, REJECTED);
        // Past the point of no return there is nothing to undo: a timeout re-enters the same
        // state, which sends the same idempotent command again (forward recovery).
        on(APPROVING_ORDER, TimedOut.class, APPROVING_ORDER);
        on(RELEASING_CREDIT, TimedOut.class, RELEASING_CREDIT);
        on(REJECTING_ORDER, TimedOut.class, REJECTING_ORDER);
    }

    /** The next state, or empty when the reply means nothing in this state (late, duplicated or foreign). */
    public Optional<CreateOrderSagaState> next(CreateOrderSagaState from, Reply reply) {
        return Optional.ofNullable(transitions.getOrDefault(from, Map.of()).get(reply.getClass()));
    }

    /** The command a state sends when the saga enters it. Terminal states send nothing. */
    public Optional<Command> onEnter(CreateOrderSagaState state, UUID sagaId, OrderRequest order) {
        return Optional.ofNullable(switch (state) {
            case RESERVING_CREDIT -> new ReserveCredit(sagaId, order.orderId(), order.customerId(), order.amount());
            case RESERVING_STOCK -> new ReserveStock(sagaId, order.orderId(), order.sku(), order.quantity());
            case APPROVING_ORDER -> new ApproveOrder(sagaId, order.orderId());
            case RELEASING_CREDIT -> new ReleaseCredit(sagaId, order.orderId(), order.customerId());
            case REJECTING_ORDER -> new RejectOrder(sagaId, order.orderId());
            case APPROVED, REJECTED -> null;
        });
    }

    /** Read-only view of the table, in declaration order. Used to render the diagram and to test the table itself. */
    public Map<CreateOrderSagaState, Map<Class<? extends Reply>, CreateOrderSagaState>> transitions() {
        return Collections.unmodifiableMap(transitions);
    }

    private void on(CreateOrderSagaState from, Class<? extends Reply> reply, CreateOrderSagaState to) {
        transitions.computeIfAbsent(from, ignored -> new LinkedHashMap<>()).put(reply, to);
    }
}
