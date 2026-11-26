package com.example.saga.orchestration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** {@code ./gradlew renderDiagram} — writes the diagram rendered from the transition table. */
public final class RenderDiagram {

    private RenderDiagram() {}

    public static void main(String[] args) throws IOException {
        var target = Path.of(args.length > 0 ? args[0] : "docs/create-order-saga.mmd");
        Files.writeString(target, MermaidRenderer.render(new CreateOrderSagaDefinition()));
        System.out.println("wrote " + target);
    }
}
