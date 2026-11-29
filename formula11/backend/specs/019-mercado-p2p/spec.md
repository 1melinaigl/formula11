# Feature Specification: Mercado P2P de tokens entre usuarios

**Feature Branch**: `019-mercado-p2p`

**Created**: 2026-11-28

**Status**: Draft

**Input**: User description: "Mercado P2P, pendiente de la entrega 2: los usuarios compran y venden tokens entre ellos sin pasar por el superusuario. Un usuario publica una oferta de compra (por ejemplo, quiere 5 tokens de un jugador cuyos tokens ya se vendieron todos al superusuario) y otro usuario entra al mercado y elige venderle. Al revés, un usuario publica una oferta de venta y otro la compra. Las ofertas quedan publicadas hasta que se completan o se cancelan. Se respetan las reglas de la feature 007: saldo y tenencias nunca negativos, transacción y auditoría inmutable por cada operación, Clock inyectado y métodos de service reutilizables. La operación P2P se cuenta en la métrica de negocio de la 016."

**Related features**: Reutiliza cuentas, tenencias, transacciones y auditoría de `specs/007-mercado-tokens/`, el precio vigente de `CotizacionVigentePort` (feature 006), el portfolio y el historial de `specs/009-portfolio-historial/`, la auditoría de web services de `specs/015-auditoria-web-services/` y la métrica `formula11.mercado.operaciones{tipo="p2p"}` de `specs/016-actuator-prometheus/contracts/metricas-negocio.md`. Respeta la constitución v2.1.0 y la estructura de paquetes por capa y área del README (capas arriba, área `mercado` adentro), controlada por `ArquitecturaTest` (014).

## Clarifications

### Session 2026-11-28

- Q: ¿El precio de una oferta es libre o queda atado a la cotización vigente? → A: Libre, pero dentro de ±50% de la cotización vigente del jugador al publicar (con la cotización de 1 crédito, entre 0,5 y 1,5). Fuera de ese rango, `422`. Evita precios absurdos sin fijar el precio.
- Q: ¿Se puede aceptar una parte de la oferta? → A: Sí. Se acepta cualquier cantidad entre 1 y la pendiente; la oferta sigue `ABIERTA` hasta que la pendiente llega a 0. Pedir más que la pendiente es `409`.
- Q: ¿Las ofertas vencen? → A: No en esta entrega. Solo se cierran al completarse o al cancelarlas.
- Q: ¿Qué se reserva y dónde? → A: Una oferta de compra reserva el importe total en la cuenta (`saldo_reservado`); una de venta reserva los tokens en la tenencia (`cantidad_reservada`). Lo reservado sigue siendo del usuario: no se mueve de tabla, así el portfolio y la evolución no cambian, pero no se puede usar para otra cosa.
- Q: ¿Qué ve un usuario de los demás? → A: El nombre del publicador en las ofertas y el nombre de la contraparte en el historial. Nunca el email, el saldo ni las tenencias de otro usuario.
- Q: ¿Puede el superusuario ver el mercado P2P? → A: Puede listar las ofertas abiertas (solo lectura), pero no publicar, aceptar, cancelar ni pedir ofertas propias (`403`).
- Q: ¿Qué pasa con un jugador `LEGACY` con ofertas, cuando la sincronización borra los legacy? → A: Se conserva, igual que un jugador con transacciones.

## Alcance

Esta feature agrega estas operaciones (contrato en `contracts/openapi-p2p.yaml`):

| Operación | Cambio |
|-----------|--------|
| `POST /api/ofertas` | Nueva: publicar una oferta de compra o de venta |
| `GET /api/ofertas` | Nueva: listar las ofertas abiertas, con filtros |
| `GET /api/ofertas/mias` | Nueva: listar las ofertas propias |
| `POST /api/ofertas/{ofertaId}/aceptar` | Nueva: aceptar una oferta (vender a una oferta de compra o comprar una oferta de venta) |
| `DELETE /api/ofertas/{ofertaId}` | Nueva: cancelar una oferta propia |
| `GET /api/usuarios/{usuarioId}/transacciones` | Existente: las operaciones P2P aparecen como compras o ventas, con la otra persona como contraparte |

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Publicar una oferta de compra y que otro usuario me venda (Priority: P1)

Como usuario, quiero publicar que compro una cantidad de tokens de un jugador a un precio, para conseguir tokens aunque el superusuario ya no tenga stock.

**Why this priority**: Es el caso que motiva la feature: cuando el superusuario vendió los 100 tokens de un jugador, la única forma de conseguirlos es comprárselos a otro usuario.

**Independent Test**: El usuario A publica una oferta de compra de 5 tokens; el usuario B, que tiene tokens del jugador, la acepta. Se comprueban saldos, tenencias, estado de la oferta, transacciones y auditorías.

**Acceptance Scenarios**:

1. **Given** el usuario A con saldo suficiente, **When** publica una oferta de compra de 5 tokens de un jugador a un precio válido, **Then** se responde `201` con la oferta `ABIERTA` y el importe (precio × cantidad) queda reservado en su cuenta.
2. **Given** una oferta de compra abierta de A, **When** el usuario B, que tiene esos tokens, la acepta por 5 tokens, **Then** B recibe el importe, A recibe los tokens, la oferta queda `COMPLETADA` y se responde `201` con la operación de B.
3. **Given** la oferta aceptada, **When** se consultan los historiales, **Then** A tiene una compra con B como contraparte y B una venta con A como contraparte, cada una con su auditoría.
4. **Given** un usuario sin saldo disponible suficiente, **When** publica una oferta de compra, **Then** se responde `422` y no se crea la oferta.

### User Story 2 - Publicar una oferta de venta y que otro usuario la compre (Priority: P1)

Como usuario, quiero publicar que vendo tokens de un jugador a un precio, para venderlos a otro usuario y no solo al superusuario.

**Why this priority**: Es el caso simétrico y completa el mercado entre usuarios.

**Independent Test**: B publica una oferta de venta de 3 tokens; A la acepta. Se comprueban saldos, tenencias, oferta, transacciones y auditorías.

**Acceptance Scenarios**:

1. **Given** el usuario B con tokens del jugador, **When** publica una oferta de venta de 3 tokens a un precio válido, **Then** se responde `201` con la oferta `ABIERTA` y esos 3 tokens quedan reservados.
2. **Given** tokens reservados en una oferta de venta, **When** B intenta venderlos al superusuario o publicarlos en otra oferta, **Then** se responde `422`, porque no son tokens disponibles.
3. **Given** la oferta de venta de B, **When** A la acepta con saldo suficiente, **Then** A paga el importe a B, recibe los tokens y la oferta se actualiza.
4. **Given** un usuario sin tokens disponibles suficientes, **When** publica una oferta de venta, **Then** se responde `422`.

### User Story 3 - Ver el mercado y mis ofertas (Priority: P1)

Como usuario, quiero ver las ofertas abiertas de un jugador y mis propias ofertas, para decidir a quién vender o comprar y seguir lo que publiqué.

**Why this priority**: Sin el listado no hay forma de elegir una oferta para aceptar.

**Independent Test**: Con ofertas de varios usuarios guardadas, consultar el listado con y sin filtros y el listado propio.

**Acceptance Scenarios**:

1. **Given** ofertas abiertas de varios usuarios, **When** se consulta el listado, **Then** se responde `200` con una página de ofertas abiertas, con jugador, publicador, cantidades, precio y si es propia.
2. **Given** el filtro por jugador y por tipo, **When** se consulta, **Then** solo aparecen esas ofertas, ordenadas por mejor precio: las de venta de menor a mayor, las de compra de mayor a menor, y a igual precio, la más antigua primero.
3. **Given** ofertas propias en distintos estados, **When** se consulta el listado propio, **Then** aparecen todas, de la más nueva a la más vieja, con opción de filtrar por estado.

### User Story 4 - Cancelar una oferta propia (Priority: P2)

Como usuario, quiero cancelar una oferta que publiqué y que todavía no se completó, para recuperar lo que tenía reservado.

**Why this priority**: Sin cancelación, el saldo o los tokens reservados quedarían bloqueados para siempre.

**Independent Test**: Publicar una oferta, aceptarla en parte y cancelarla. Se comprueba que se libera solo lo pendiente.

**Acceptance Scenarios**:

1. **Given** una oferta propia abierta, **When** la cancelo, **Then** queda `CANCELADA`, se libera lo reservado que seguía pendiente y se responde `200`.
2. **Given** una oferta de otro usuario, **When** intento cancelarla, **Then** se responde `403`.
3. **Given** una oferta ya completada o cancelada, **When** intento cancelarla, **Then** se responde `409`.

### User Story 5 - Operar P2P desde el service y concurrentemente (Priority: P2)

Como sistema, necesito que publicar, aceptar y cancelar sean métodos de service reutilizables y que dos aceptaciones simultáneas no vendan dos veces lo mismo.

**Why this priority**: Lo exigen la constitución (secciones 9 y 10) y la consistencia del mercado.

**Independent Test**: Dos usuarios aceptan a la vez la misma oferta por toda su cantidad: una sola aceptación tiene éxito.

**Acceptance Scenarios**:

1. **Given** una oferta abierta de 1 token, **When** dos usuarios la aceptan a la vez, **Then** una aceptación tiene éxito y la otra recibe `409`, sin saldos ni tenencias negativos.
2. **Given** un `Clock` fijo, **When** se publica y se acepta una oferta, **Then** las fechas de la oferta, la transacción y la auditoría son las del `Clock`.

## Edge Cases

- Jugador u oferta inexistente: `404`.
- Usuario no autenticado: `401`.
- El superusuario no publica, no acepta, no cancela ni tiene ofertas propias: `403` ("El superusuario no puede operar en el mercado").
- Un usuario no puede aceptar su propia oferta: `422`.
- La cantidad de una oferta y de una aceptación es un entero entre 1 y 100; fuera de rango, `400`.
- El precio unitario es positivo, con hasta 4 decimales (si no, `400`) y dentro de ±50% de la cotización vigente al publicar (si no, `422`).
- Aceptar más tokens de los que le quedan a la oferta: `409`, indicando la cantidad pendiente. Aceptar una parte deja la oferta abierta.
- Una oferta abierta no vence: sigue publicada hasta completarse o cancelarse.
- Un jugador `LEGACY` con ofertas no se borra en la sincronización del catálogo.
- Las ofertas propias del listado general vienen marcadas como propias, para que el frontend no ofrezca aceptarlas.
- Saldo, saldo reservado, tenencias y tokens reservados nunca quedan negativos, y lo reservado nunca supera lo que se tiene.
- Una oferta que se completa o se cancela no se puede volver a abrir.

## Requirements *(mandatory)*

### Functional Requirements

**Ofertas**

- **FR-001**: Un usuario MUST poder publicar una oferta de tipo `COMPRA` o `VENTA` de un jugador, con cantidad entera entre 1 y 100 y precio unitario positivo con hasta 4 decimales.
- **FR-001a**: El precio unitario MUST estar entre el 50% y el 150% de la cotización vigente del jugador al momento de publicar, obtenida por `CotizacionVigentePort`; si no, `422`.
- **FR-002**: Una oferta MUST tener estado `ABIERTA`, `COMPLETADA` o `CANCELADA`, una cantidad total, una cantidad pendiente, fecha de creación y, si se cerró, fecha de cierre.
- **FR-003**: Al publicar una oferta de compra, el sistema MUST reservar en la cuenta del usuario el importe precio × cantidad; si su saldo disponible (saldo menos reservado) no alcanza, MUST rechazarla con `422`.
- **FR-004**: Al publicar una oferta de venta, el sistema MUST reservar los tokens en la tenencia del usuario; si sus tokens disponibles (cantidad menos reservada) no alcanzan, MUST rechazarla con `422`.
- **FR-005**: Lo reservado MUST seguir siendo del usuario (forma parte de su saldo y de su tenencia, y se ve en el portfolio), pero NO puede usarse para otra oferta, para comprar ni para vender al superusuario.

**Aceptación**

- **FR-006**: Otro usuario MUST poder aceptar una oferta abierta indicando una cantidad entre 1 y la pendiente (aceptación parcial). Si es de compra, el que acepta vende; si es de venta, el que acepta compra. Un usuario no puede aceptar su propia oferta (`422`).
- **FR-007**: La operación MUST hacerse al precio de la oferta: el comprador paga precio × cantidad y el vendedor recibe lo mismo.
- **FR-008**: El que acepta MUST tener disponible lo que entrega (tokens si vende, saldo si compra); si no, `422`.
- **FR-009**: Si la oferta ya no está abierta o no tiene esa cantidad pendiente, MUST rechazarse con `409`.
- **FR-010**: Al aceptar, MUST descontarse lo reservado del publicador, transferirse tokens y créditos y actualizarse la cantidad pendiente; con pendiente 0, la oferta pasa a `COMPLETADA`.
- **FR-011**: El precio promedio de la tenencia del comprador MUST recalcularse como en la compra al superusuario; la del vendedor no cambia.

**Cancelación**

- **FR-012**: Solo el publicador MUST poder cancelar su oferta abierta; se libera lo reservado pendiente y queda `CANCELADA`. Las ofertas no vencen solas.
- **FR-012a**: La sincronización del catálogo MUST conservar los jugadores `LEGACY` que tengan ofertas, además de los que tienen transacciones.

**Consultas**

- **FR-013**: El sistema MUST listar las ofertas abiertas paginadas, con filtros opcionales por jugador y tipo, ordenadas por mejor precio y antigüedad; cada oferta indica si es del usuario que consulta.
- **FR-014**: El sistema MUST listar las ofertas propias paginadas, de la más nueva a la más vieja, con filtro opcional por estado.

**Registro, auditoría y métricas**

- **FR-015**: Cada aceptación MUST registrar dos transacciones: una `COMPRA` del comprador con el vendedor como contraparte y una `VENTA` del vendedor con el comprador como contraparte, las dos con la referencia a la oferta.
- **FR-016**: Cada transacción P2P MUST tener su auditoría append-only con el estado anterior y posterior de ese usuario (saldo, saldo reservado, tokens y tokens reservados) y de la oferta.
- **FR-017**: El historial de transacciones MUST mostrar como contraparte el nombre del otro usuario en las operaciones P2P y `superusuario` en las demás.
- **FR-018**: Cada aceptación confirmada MUST sumar una operación `p2p` a la métrica de negocio de la 016.

**Reglas generales**

- **FR-019**: El superusuario MUST recibir `403` al publicar, aceptar, cancelar o pedir sus ofertas.
- **FR-020**: Publicar, aceptar y cancelar MUST ser métodos de service reutilizables, sin depender de HTTP (constitución, sección 10).
- **FR-021**: Las fechas MUST salir del `Clock` inyectado (constitución, sección 9).
- **FR-022**: Cada operación MUST ser atómica y MUST impedir condiciones de carrera que acepten dos veces lo mismo o gasten dos veces lo reservado.
- **FR-023**: Importes en `BigDecimal` con 4 decimales y redondeo `HALF_UP`; cantidades enteras.
- **FR-024**: Las migraciones MUST ubicarse en el rango Flyway `V40` a `V49`.
- **FR-025**: Mensajes de error en español; Swagger y Postman actualizados.

### Key Entities

- **Oferta**: Publicación de un usuario para comprar o vender tokens de un jugador a un precio, con cantidad total, cantidad pendiente, estado y fechas.
- **Cuenta** (007): suma el saldo reservado por ofertas de compra abiertas.
- **Tenencia** (007): suma la cantidad reservada por ofertas de venta abiertas.
- **Transacción** (007): suma la referencia opcional a la oferta que la originó.
- **Auditoría de mercado** (007): una por transacción, también para las P2P.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: El 100% de las aceptaciones válidas deja saldos, tenencias, reservas, oferta, transacciones y auditorías consistentes.
- **SC-002**: El 100% de las publicaciones sin saldo o tokens disponibles se rechaza sin cambios.
- **SC-003**: Para cada jugador, la suma de tokens de todas las tenencias sigue siendo 100 después de cualquier operación P2P.
- **SC-004**: La suma de saldos de los usuarios no cambia con una operación P2P: lo que paga el comprador lo recibe el vendedor.
- **SC-005**: Dos aceptaciones simultáneas de la misma oferta nunca venden más que su cantidad pendiente, verificado con un test de integración sobre PostgreSQL.
- **SC-006**: Al cancelar, el reservado liberado es exactamente el pendiente de la oferta.
- **SC-007**: Las compras y ventas al superusuario siguen funcionando igual; los tests existentes pasan sin cambios.

## Assumptions

- Las operaciones P2P se registran con los tipos `COMPRA` y `VENTA` existentes, así el portfolio, la evolución y el historial las incluyen sin cambios de lógica.
- El precio de una operación P2P es el de la oferta, no la cotización vigente; por eso la transacción no lleva estrategia ni versión.
- Publicar y cancelar no generan transacción ni auditoría de mercado (no mueven créditos ni tokens entre usuarios); quedan en la propia oferta y en el log estructurado.
- La pantalla del frontend es la feature `frontend/specs/009-mercado-p2p`.
