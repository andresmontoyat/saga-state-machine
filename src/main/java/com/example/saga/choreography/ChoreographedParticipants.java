package com.example.saga.choreography;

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

/**
 * The same saga with no coordinator. Each service subscribes to the events it cares about and
 * announces what it did. The flow exists only as the sum of these subscriptions, spread across
 * three services: to know what happens after OutOfStock you have to read all of them.
 */
public final class ChoreographedParticipants {

    private final MessageBus bus;
    private final Orders orders;

    private ChoreographedParticipants(MessageBus bus, Orders orders) {
        this.bus = bus;
        this.orders = orders;
    }

    public static ChoreographedParticipants wire(MessageBus bus, CustomerCredit credit, Inventory inventory, Orders orders) {
        customerService(bus, credit);
        inventoryService(bus, inventory);
        orderService(bus, orders);
        return new ChoreographedParticipants(bus, orders);
    }

    /** Placing an order is the only entry point: the order service records it and announces it. */
    public void place(OrderRequest order) {
        orders.createPending(order.orderId());
        bus.publish(new OrderCreated(order.orderId(), order.customerId(), order.sku(), order.quantity(), order.amount()));
    }

    private static void customerService(MessageBus bus, CustomerCredit credit) {
        bus.subscribe(OrderCreated.class, e -> bus.publish(credit.reserve(e.orderId(), e.amount())
                ? new CreditReserved(e.orderId(), e.customerId(), e.sku(), e.quantity())
                : new CreditLimitExceeded(e.orderId())));
        // The compensation lives here, reacting to an event from the inventory service.
        bus.subscribe(OutOfStock.class, e -> {
            credit.release(e.orderId());
            bus.publish(new CreditReleased(e.orderId()));
        });
    }

    private static void inventoryService(MessageBus bus, Inventory inventory) {
        bus.subscribe(CreditReserved.class, e -> bus.publish(inventory.reserve(e.orderId(), e.sku(), e.quantity())
                ? new StockReserved(e.orderId())
                : new OutOfStock(e.orderId(), e.customerId())));
    }

    private static void orderService(MessageBus bus, Orders orders) {
        bus.subscribe(StockReserved.class, e -> orders.approve(e.orderId()));
        bus.subscribe(CreditLimitExceeded.class, e -> orders.reject(e.orderId()));
        bus.subscribe(CreditReleased.class, e -> orders.reject(e.orderId()));
    }
}
