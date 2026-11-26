package com.example.saga.orchestration;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** The committed diagram is rendered from the table. If someone edits one without the other, the build goes red. */
class DiagramIsUpToDateTest {

    @Test
    void should_match_the_diagram_committed_in_docs() throws IOException {
        var committed = Files.readString(Path.of("docs/create-order-saga.mmd"));

        assertThat(MermaidRenderer.render(new CreateOrderSagaDefinition()))
                .as("run ./gradlew renderDiagram and commit docs/create-order-saga.mmd")
                .isEqualTo(committed);
    }
}
