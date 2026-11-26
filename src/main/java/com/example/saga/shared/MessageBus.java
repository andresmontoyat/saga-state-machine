package com.example.saga.shared;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.function.Consumer;

/**
 * In-memory stand-in for a broker. Messages are delivered in FIFO order and a handler that
 * publishes while it is being called does not recurse: the new message waits in the queue.
 * That keeps the examples deterministic and close to how an asynchronous broker behaves.
 */
public final class MessageBus {

    private final Map<Class<?>, List<Consumer<Object>>> handlers = new HashMap<>();
    private final Queue<Object> pending = new ArrayDeque<>();
    private final List<Object> published = new ArrayList<>();
    private boolean isDelivering;

    public <T> void subscribe(Class<T> type, Consumer<? super T> handler) {
        handlers.computeIfAbsent(type, ignored -> new ArrayList<>()).add(message -> handler.accept(type.cast(message)));
    }

    public void publish(Object message) {
        published.add(message);
        pending.add(message);
        if (!isDelivering) {
            deliverPending();
        }
    }

    /** Every message ever published, in order. Tests read the conversation from here. */
    public List<Object> published() {
        return Collections.unmodifiableList(published);
    }

    private void deliverPending() {
        isDelivering = true;
        try {
            while (!pending.isEmpty()) {
                deliver(pending.poll());
            }
        } finally {
            isDelivering = false;
        }
    }

    private void deliver(Object message) {
        handlers.getOrDefault(message.getClass(), List.of()).forEach(handler -> handler.accept(message));
    }
}
