package com.example.saga.choreography;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.saga.choreography.Event.CreditLimitExceeded;
import com.example.saga.choreography.Event.CreditReleased;
import com.example.saga.choreography.Event.CreditReserved;
import com.example.saga.choreography.Event.OrderCreated;
import com.example.saga.choreography.Event.OutOfStock;
import com.example.saga.choreography.Event.StockReserved;
import com.example.saga.participants.CustomerCredit;
import com.example.saga.participants.Inventory;
import com.example.saga.participants.Orders;
import com.example.saga.shared.MessageBus;
import com.example.saga.shared.OrderRequest;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The same three scenarios as the orchestrated saga, so the two styles can be read side by side. */
class ChoreographedParticipantsTest {

    private static final OrderRequest ORDER = new OrderRequest("order-1", "customer-1", "sku-1", 2, 300);

    private final MessageBus bus = new MessageBus();
    private final Orders orders = new Orders();

    @Test
    void should_approve_the_order_when_credit_and_stock_are_reserved() {
        var credit = new CustomerCredit(1_000);
        ChoreographedParticipants.wire(bus, credit, new Inventory().stock("sku-1", 5), orders).place(ORDER);

        assertThat(orders.statusOf("order-1")).contains(Orders.Status.APPROVED);
        assertThat(eventsPublished()).containsExactly(OrderCreated.class, CreditReserved.class, StockReserved.class);
    }

    @Test
    void should_reject_without_touching_stock_when_credit_is_exceeded() {
        var inventory = new Inventory().stock("sku-1", 5);
        ChoreographedParticipants.wire(bus, new CustomerCredit(100), inventory, orders).place(ORDER);

        assertThat(orders.statusOf("order-1")).contains(Orders.Status.REJECTED);
        assertThat(eventsPublished()).containsExactly(OrderCreated.class, CreditLimitExceeded.class);
        assertThat(inventory.available("sku-1")).isEqualTo(5);
    }

    @Test
    void should_release_the_credit_before_rejecting_when_stock_runs_out() {
        var credit = new CustomerCredit(1_000);
        ChoreographedParticipants.wire(bus, credit, new Inventory().stock("sku-1", 1), orders).place(ORDER);

        assertThat(eventsPublished()).containsExactly(
                OrderCreated.class, CreditReserved.class, OutOfStock.class, CreditReleased.class);
        assertThat(credit.available()).isEqualTo(1_000);
        assertThat(orders.statusOf("order-1")).contains(Orders.Status.REJECTED);
    }

    private List<Class<?>> eventsPublished() {
        return bus.published().stream().<Class<?>>map(Object::getClass).toList();
    }
}
