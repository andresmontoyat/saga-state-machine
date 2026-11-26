package com.example.saga.participants;

import java.util.HashMap;
import java.util.Map;

/** The inventory service's local state: units on hand per product and what each order holds. */
public final class Inventory {

    private final Map<String, Integer> onHand = new HashMap<>();
    private final Map<String, Reservation> reservations = new HashMap<>();

    public Inventory stock(String sku, int units) {
        onHand.merge(sku, units, Integer::sum);
        return this;
    }

    /** Returns false when there are not enough units. Reserving the same order twice is a no-op. */
    public boolean reserve(String orderId, String sku, int quantity) {
        if (reservations.containsKey(orderId)) {
            return true;
        }
        if (available(sku) < quantity) {
            return false;
        }
        onHand.merge(sku, -quantity, Integer::sum);
        reservations.put(orderId, new Reservation(sku, quantity));
        return true;
    }

    /** Compensation. Releasing an order that holds nothing is a no-op. */
    public void release(String orderId) {
        var reservation = reservations.remove(orderId);
        if (reservation != null) {
            onHand.merge(reservation.sku(), reservation.quantity(), Integer::sum);
        }
    }

    public int available(String sku) {
        return onHand.getOrDefault(sku, 0);
    }

    private record Reservation(String sku, int quantity) {}
}
