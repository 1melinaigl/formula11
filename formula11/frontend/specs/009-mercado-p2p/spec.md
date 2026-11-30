# Feature Specification: Mercado P2P

**Feature Branch**: `019-mercado-p2p` (backend y frontend en la misma rama)
**Created**: 2026-11-29
**Status**: Draft
**Input**: Pantalla del mercado P2P de la entrega 3, sobre el backend `backend/specs/019-mercado-p2p`: "los usuarios hacen ofertas y compran entre sí los tokens. Por ejemplo, el usuario A quiere 5 tokens de un jugador (ya se compraron todos al superusuario) y publica una oferta de compra; el usuario B entra al mercado y elige venderle. Y al revés: uno ofrece vender y otro compra. Todo en la misma pantalla, con pestañas para diferenciar las ofertas de venta de las de compra."

## Clarifications

### Session 2026-11-29

- Q: ¿Cómo se organiza la pantalla? → A: Una sola pantalla `/mercado` con tres pestañas: **Comprar** (ofertas de venta de otros usuarios), **Vender** (ofertas de compra de otros usuarios) y **Mis ofertas**. Abre en Comprar. No hay pestaña "Todas": mezclaría compras y ventas, que se leen distinto; sin jugador elegido, Comprar y Vender ya muestran las ofertas de todos los jugadores.
- Q: ¿Dónde se publica una oferta? → A: Con un jugador elegido (`/mercado?jugadorId={id}`, al que se llega desde el detalle con el botón "Ofertas P2P"), el botón "Publicar oferta" abre un panel arriba de las pestañas. Al publicar, el panel se cierra y se muestra Mis ofertas. Sin jugador elegido, la pantalla explica que hay que elegir uno desde el catálogo.
- Q: ¿Qué contrato gobierna la pantalla? → A: `backend/specs/019-mercado-p2p/contracts/openapi-p2p.yaml`, que sigue las convenciones del contrato 005 y reutiliza `JugadorResponse`, `OperacionResponse` y `Error`.
- Q: ¿Se puede aceptar una parte de una oferta? → A: Sí. Al tocar "Comprar" o "Vender" en una fila se abre un campo de cantidad (de 1 a la pendiente, arranca en la pendiente) con "Confirmar" y "Volver".
- Q: ¿Qué ve el superusuario? → A: No opera en el mercado: el menú no muestra "Mercado P2P" y `/mercado` le muestra un aviso, igual que el portfolio.

## User Scenarios & Testing

### User Story 1 - Comprar y vender desde las pestañas (Priority: P1)

Como usuario, quiero ver en una pestaña lo que otros venden y en otra lo que otros quieren comprar, para elegir una oferta y operar.

**Independent Test**: Con MSW, `/mercado?jugadorId=7` abre en Comprar con las ofertas de venta; en Vender, al tocar "Vender" en una oferta, ingresar 2 y confirmar, se envía `POST /api/ofertas/{id}/aceptar` con `{ cantidad: 2 }`, se muestra el resultado y se vuelve a pedir la lista.

**Acceptance Scenarios**:

1. **Given** ofertas abiertas, **Then** Comprar lista las de venta (de la más barata a la más cara) y Vender las de compra (de la más cara a la más barata), con publicador, tokens pendientes, precio y total; el orden lo da el backend.
2. **Given** las pestañas, **When** el usuario usa las flechas izquierda y derecha, Inicio o Fin, **Then** cambia la pestaña y el foco.
3. **Given** una oferta, **When** el usuario elige la cantidad y confirma, **Then** se muestra "Compraste…" o "Vendiste…" con el total, el saldo y un link al historial.
4. **Given** una oferta propia, **Then** la fila muestra "Tuya" sin botón.
5. **Given** una aceptación en curso, **Then** "Confirmar" queda deshabilitado ("Enviando...") y un segundo envío se ignora.
6. **Given** un `409` (otro usuario la tomó) o un `422`, **Then** se muestra el mensaje con su `correlationId` y se vuelve a pedir la lista.

### User Story 2 - Publicar una oferta (Priority: P1)

**Independent Test**: En `/mercado?jugadorId=7`, "Publicar oferta" → "Quiero comprar", 5 tokens a 1,25 → se envía `POST /api/ofertas` con `{ jugadorId: 7, tipo: 'COMPRA', cantidad: 5, precioUnitario: 1.25 }`, el panel se cierra y se abre Mis ofertas.

**Acceptance Scenarios**:

1. **Given** el panel abierto, **Then** muestra el precio de referencia, el rango permitido (50% a 150%), el saldo, los tokens del jugador y el total de la oferta.
2. **Given** datos inválidos, **Then** se muestra el primer error: cantidad vacía, no entera o fuera de 1–100; precio vacío, no positivo o con más de 4 decimales; precio fuera del rango; total mayor al saldo (compra); cantidad mayor a los tokens (venta).
3. **Given** una publicación exitosa, **Then** se muestra "Publicaste una oferta de…", el panel se cierra y queda seleccionada Mis ofertas.
4. **Given** un `422`, **Then** se muestra el mensaje con su `correlationId` y el panel sigue abierto.
5. **Given** el panel abierto, **When** el usuario toca "Cerrar", **Then** se cierra sin enviar nada.

### User Story 3 - Mis ofertas (Priority: P2)

1. **Given** ofertas propias, **Then** la pestaña muestra fecha, jugador, tipo, pendientes de total, precio y estado, con filtros Todas, Abiertas, Completadas y Canceladas.
2. **Given** una oferta abierta, **When** el usuario toca "Cancelar", **Then** se envía `DELETE /api/ofertas/{id}`, se muestra "Cancelaste la oferta. Se liberó lo reservado." y se vuelve a pedir la lista.
3. **Given** una oferta completada o cancelada, **Then** no tiene "Cancelar".

### User Story 4 - Accesos (Priority: P2)

1. **Given** un `USUARIO`, **Then** el menú muestra "Mercado P2P", el detalle del jugador muestra "Ofertas P2P" y el encabezado dice "Mercado P2P".
2. **Given** el `SUPERUSUARIO`, **Then** no ve esos accesos y `/mercado` muestra "El superusuario no opera en el mercado P2P.".
3. **Given** sin sesión, **Then** `/mercado` muestra el acceso denegado. Esc vuelve al menú.
4. **Given** el historial, **Then** las operaciones P2P muestran la contraparte y la marca "(P2P)".

## Edge Cases

- Pestaña sin ofertas: "No hay ofertas de venta abiertas." / "No hay ofertas de compra abiertas." / "No tenés ofertas.".
- Solo se piden los datos de la pestaña abierta; el saldo y los tokens, solo con el panel Publicar abierto.
- Un `401` limpia la sesión. Si falla el precio de referencia, el panel lo explica y no deja publicar.
- 10 ofertas por página, con la paginación existente.

## Requirements

- **FR-001**: Ruta `/mercado`, con `jugadorId` opcional; pestañas con `role="tablist"`, `tab` y `tabpanel`.
- **FR-002**: Solo endpoints de `openapi-p2p.yaml`, por el cliente de API y hooks.
- **FR-003**: Validaciones iguales a las del DTO del backend y la banda de precio; el backend es la autoridad.
- **FR-004**: Después de publicar, aceptar o cancelar (o de un `409`/`422`) se vuelve a pedir la pestaña abierta; nunca se reenvía una operación.
- **FR-005**: Errores en español con `correlationId`.
- **FR-006**: Accesos para `USUARIO`, ocultos para el `SUPERUSUARIO`; marca P2P en el historial.

## Success Criteria

- **SC-001**: Los escenarios de las cuatro historias pasan con MSW.
- **SC-002**: `npm test`, `npm run lint` y `npm run build` pasan sin modificar tests existentes.
- **SC-003**: La pantalla reutiliza las clases del mockup (tablas del ranking, chips, paneles y botones).
