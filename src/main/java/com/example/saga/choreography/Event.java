package com.example.saga.choreography;

/**
 * Facts each service announces. There are no commands: nobody tells anyone what to do.
 * Notice what CreditReserved has to carry: the product and quantity, which the customer service
 * does not care about, only because the next service in the chain needs them.
 */
public sealed interface Event {

    String orderId();

    record OrderCreated(String orderId, String customerId, String sku, int quantity, long amount) implements Event {}

    record CreditReserved(String orderId, String customerId, String sku, int quantity) implements Event {}

    record CreditLimitExceeded(String orderId) implements Event {}

    record StockReserved(String orderId) implements Event {}

    record OutOfStock(String orderId, String customerId) implements Event {}

    record CreditReleased(String orderId) implements Event {}
}
