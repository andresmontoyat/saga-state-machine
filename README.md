# saga-state-machine

La misma saga de pedido escrita de dos formas: **orquestada**, con el orquestador modelado como una
máquina de estados, y **coreografiada**, sin coordinador. Es el ejemplo de la nota
[Sagas: el orquestador como máquina de estados](https://blog.andresmontoyat.dev/posts/sagas-orquestador-maquina-de-estados/).

Java 21, Gradle, sin frameworks. El bus de mensajes es en memoria y síncrono para que los tests sean
deterministas; en producción iría un broker y un outbox.

```bash
./gradlew test            # 26 tests
./gradlew renderDiagram   # regenera docs/create-order-saga.mmd desde la tabla de transiciones
```

## La saga

Crear un pedido: reservar crédito del cliente, reservar stock y aprobar. Si el stock falla, se libera
el crédito (compensación) y se rechaza el pedido. Si una respuesta no llega, el timeout es una
transición más.

El diagrama no está dibujado a mano: lo genera `MermaidRenderer` a partir de la tabla, y
`DiagramIsUpToDateTest` falla si el fichero versionado no coincide con el código.

```mermaid
stateDiagram-v2
    [*] --> RESERVING_CREDIT
    RESERVING_CREDIT --> RESERVING_STOCK : CreditReserved
    RESERVING_CREDIT --> REJECTING_ORDER : CreditRejected
    RESERVING_CREDIT --> RELEASING_CREDIT : TimedOut
    RESERVING_STOCK --> APPROVING_ORDER : StockReserved
    RESERVING_STOCK --> RELEASING_CREDIT : StockRejected
    RESERVING_STOCK --> RELEASING_CREDIT : TimedOut
    APPROVING_ORDER --> APPROVED : OrderApproved
    APPROVING_ORDER --> APPROVING_ORDER : TimedOut
    RELEASING_CREDIT --> REJECTING_ORDER : CreditReleased
    RELEASING_CREDIT --> RELEASING_CREDIT : TimedOut
    REJECTING_ORDER --> REJECTED : OrderRejected
    REJECTING_ORDER --> REJECTING_ORDER : TimedOut
    APPROVED --> [*]
    REJECTED --> [*]
```

## Dónde está cada cosa

| Paquete | Qué hay |
|---|---|
| `orchestration` | `CreateOrderSagaDefinition` (la tabla: estado + respuesta → siguiente estado, y el comando que envía cada estado al entrar), `CreateOrderSaga` (el orquestador: cargar, consultar la tabla, guardar, enviar), `SagaInstance` con versión para bloqueo optimista, y el barrido de timeouts |
| `choreography` | La misma saga sin coordinador: cada servicio reacciona a eventos de otro |
| `participants` | Crédito, inventario y pedidos. Todas las operaciones, compensaciones incluidas, son idempotentes |
| `shared` | El bus en memoria y la petición de pedido |

## Lo que muestran los tests

- La tabla se prueba sin ejecutar mensajes: ningún estado sin salida, todos alcanzables, ninguno
  sale de un estado final, y todo estado que espera una respuesta maneja el timeout.
- Una respuesta duplicada o tardía no avanza la saga dos veces: queda registrada como ignorada.
- Un timeout mientras se reserva crédito compensa igualmente, porque la reserva pudo hacerse y la
  respuesta solo llegar tarde. Liberar es idempotente.
- Pasado el punto de no retorno, un timeout reenvía el mismo comando (recuperación hacia delante).
- La coreografía corre los mismos tres escenarios, para leer los dos estilos lado a lado.

## Lo que este ejemplo no hace

- Guardar el estado y enviar el comando de forma atómica: en producción, outbox en la misma
  transacción.
- Ejecutar el barrido de timeouts en una sola réplica: en producción, un lock distribuido (ShedLock o
  similar). Si cada réplica barre, cada una envía su propia compensación.

Licencia MIT.
