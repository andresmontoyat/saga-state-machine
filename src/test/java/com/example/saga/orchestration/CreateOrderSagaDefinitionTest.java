package com.example.saga.orchestration;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.saga.orchestration.Reply.CreditReserved;
import com.example.saga.orchestration.Reply.OrderApproved;
import com.example.saga.orchestration.Reply.TimedOut;
import com.example.saga.shared.OrderRequest;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Tests on the table itself. Because the saga is data, its shape can be checked without
 * running a single message: no dead ends, no unreachable states, no way out of a terminal state.
 */
class CreateOrderSagaDefinitionTest {

    private static final UUID SAGA_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final OrderRequest ORDER = new OrderRequest("order-1", "customer-1", "sku-1", 1, 10);

    private final CreateOrderSagaDefinition definition = new CreateOrderSagaDefinition();

    @Test
    void should_give_every_non_terminal_state_a_way_out() {
        Arrays.stream(CreateOrderSagaState.values())
                .filter(state -> !state.isTerminal())
                .forEach(state -> assertThat(definition.transitions().get(state)).as(state.name()).isNotEmpty());
    }

    @Test
    void should_handle_a_timeout_in_every_state_that_waits_for_an_answer() {
        Arrays.stream(CreateOrderSagaState.values())
                .filter(state -> !state.isTerminal())
                .forEach(state -> assertThat(definition.next(state, new TimedOut(SAGA_ID))).as(state.name()).isPresent());
    }

    @Test
    void should_never_leave_a_terminal_state() {
        assertThat(definition.transitions()).doesNotContainKeys(CreateOrderSagaState.APPROVED, CreateOrderSagaState.REJECTED);
    }

    @Test
    void should_reach_every_state_from_the_initial_one() {
        assertThat(reachableFrom(CreateOrderSagaDefinition.INITIAL)).containsExactlyInAnyOrder(CreateOrderSagaState.values());
    }

    @Test
    void should_send_a_command_on_entering_every_non_terminal_state_and_none_on_terminal_ones() {
        Arrays.stream(CreateOrderSagaState.values()).forEach(state ->
                assertThat(definition.onEnter(state, SAGA_ID, ORDER).isPresent()).as(state.name()).isEqualTo(!state.isTerminal()));
    }

    @Test
    void should_refuse_a_reply_that_means_nothing_in_the_current_state() {
        assertThat(definition.next(CreateOrderSagaState.RESERVING_CREDIT, new OrderApproved(SAGA_ID))).isEmpty();
        assertThat(definition.next(CreateOrderSagaState.APPROVED, new CreditReserved(SAGA_ID))).isEmpty();
    }

    private Set<CreateOrderSagaState> reachableFrom(CreateOrderSagaState start) {
        var reached = EnumSet.of(start);
        var pending = new ArrayDeque<>(reached);
        while (!pending.isEmpty()) {
            definition.transitions().getOrDefault(pending.poll(), java.util.Map.of()).values().stream()
                    .filter(reached::add)
                    .forEach(pending::add);
        }
        return reached;
    }
}
