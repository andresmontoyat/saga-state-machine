package com.example.saga.orchestration;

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
import com.example.saga.participants.CustomerCredit;
import com.example.saga.participants.Inventory;
import com.example.saga.participants.Orders;
import com.example.saga.shared.MessageBus;

/**
 * The participants' side of orchestration: each one handles a command and replies. None of
 * them knows which step comes next, or that there is a saga at all beyond the id it echoes.
 */
public final class OrchestratedParticipants {

    private OrchestratedParticipants() {}

    public static void wire(MessageBus bus, CustomerCredit credit, Inventory inventory, Orders orders) {
        bus.subscribe(ReserveCredit.class, c -> bus.publish(credit.reserve(c.orderId(), c.amount())
                ? new CreditReserved(c.sagaId()) : new CreditRejected(c.sagaId())));
        bus.subscribe(ReleaseCredit.class, c -> {
            credit.release(c.orderId());
            bus.publish(new CreditReleased(c.sagaId()));
        });
        bus.subscribe(ReserveStock.class, c -> bus.publish(inventory.reserve(c.orderId(), c.sku(), c.quantity())
                ? new StockReserved(c.sagaId()) : new StockRejected(c.sagaId())));
        bus.subscribe(ApproveOrder.class, c -> {
            orders.approve(c.orderId());
            bus.publish(new OrderApproved(c.sagaId()));
        });
        bus.subscribe(RejectOrder.class, c -> {
            orders.reject(c.orderId());
            bus.publish(new OrderRejected(c.sagaId()));
        });
    }
}
