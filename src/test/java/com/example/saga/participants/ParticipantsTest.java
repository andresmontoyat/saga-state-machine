package com.example.saga.participants;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** A saga retries. Every participant operation, compensations included, must be safe to repeat. */
class ParticipantsTest {

    @Test
    void should_reserve_credit_only_once_when_the_same_order_is_reserved_twice() {
        var credit = new CustomerCredit(1_000);

        credit.reserve("order-1", 300);
        credit.reserve("order-1", 300);

        assertThat(credit.available()).isEqualTo(700);
    }

    @Test
    void should_release_credit_safely_twice() {
        var credit = new CustomerCredit(1_000);
        credit.reserve("order-1", 300);

        credit.release("order-1");
        credit.release("order-1");

        assertThat(credit.available()).isEqualTo(1_000);
    }

    @Test
    void should_return_reserved_units_once_when_stock_is_released_twice() {
        var inventory = new Inventory().stock("sku-1", 5);
        inventory.reserve("order-1", "sku-1", 2);

        inventory.release("order-1");
        inventory.release("order-1");

        assertThat(inventory.available("sku-1")).isEqualTo(5);
    }

    @Test
    void should_not_approve_an_order_that_was_already_rejected() {
        var orders = new Orders();
        orders.createPending("order-1");
        orders.reject("order-1");

        orders.approve("order-1");

        assertThat(orders.statusOf("order-1")).contains(Orders.Status.REJECTED);
    }
}
