plugins {
    java
}

group = "com.example"
version = "1.0.0"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
}

dependencies {
    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.assertj:assertj-core:3.27.3")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("passed", "failed")
    }
}

// Regenerates docs/create-order-saga.mmd from the transition table. The test
// DiagramIsUpToDateTest fails if the committed diagram drifts from the code.
tasks.register<JavaExec>("renderDiagram") {
    group = "documentation"
    description = "Writes the saga state diagram, rendered from the transition table, to docs/"
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass = "com.example.saga.orchestration.RenderDiagram"
    args("docs/create-order-saga.mmd")
}
