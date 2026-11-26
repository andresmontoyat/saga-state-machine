package com.example.saga.orchestration;

import java.util.Arrays;
import java.util.StringJoiner;

/** Draws the transition table as a Mermaid state diagram. The diagram is generated, never drawn by hand. */
public final class MermaidRenderer {

    private MermaidRenderer() {}

    public static String render(CreateOrderSagaDefinition definition) {
        var lines = new StringJoiner("\n", "", "\n");
        lines.add("stateDiagram-v2");
        lines.add("    [*] --> " + CreateOrderSagaDefinition.INITIAL);
        definition.transitions().forEach((from, replies) -> replies.forEach((reply, to) ->
                lines.add("    %s --> %s : %s".formatted(from, to, reply.getSimpleName()))));
        Arrays.stream(CreateOrderSagaState.values())
                .filter(CreateOrderSagaState::isTerminal)
                .forEach(terminal -> lines.add("    %s --> [*]".formatted(terminal)));
        return lines.toString();
    }
}
