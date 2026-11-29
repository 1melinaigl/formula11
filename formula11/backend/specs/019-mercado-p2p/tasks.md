---
description: "Tareas para implementar el mercado P2P"
---

# Tasks: Mercado P2P de tokens entre usuarios

**Input**: Documentos de diseño en `specs/019-mercado-p2p/`

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/openapi-p2p.yaml](contracts/openapi-p2p.yaml), [quickstart.md](quickstart.md)

**Tests**: Se incluyen. Los piden la spec (SC-001 a SC-007) y la constitución (punto 6). En cada historia, los tests se escriben primero y tienen que fallar antes de implementar.

**Organization**: Una fase por historia de usuario de la spec, en orden de prioridad.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: se puede hacer en paralelo (otro archivo, sin depender de tareas pendientes).
- **[Story]**: historia de la spec (US1 a US5).

## Path Conventions

- Todo se ejecuta desde `formula11/backend`.
- Código: `src/main/java/com/formula11/{model,persistence,service,dto,controller}/mercado/`.
- Tests: `src/test/java/com/formula11/{unit,integration,e2e}/.../mercado/`.

## Restricciones

- No modificar ni borrar tests existentes (constitución, punto 6).
- No cambiar los constructores de `MercadoService` ni de `SincronizacionService` (los usan tests existentes).
- Sin cambios en `SecurityConfig`: `/api/ofertas/**` queda cubierto por `anyRequest().authenticated()`.
- Migraciones solo en V40–V49.

---

## Phase 1: Setup

- [ ] T001 Registrar el baseline: correr `mvn verify` en `formula11/backend` sobre `dev` (con la 014, la 015 y la 016) y anotar el resultado debajo de esta tarea.

---

## Phase 2: Foundational (bloquea todas las historias)

**Purpose**: esquema, reservas en cuenta y tenencia, y la entidad `Oferta`.

- [X] T002 [P] Test unitario `ReservasMercadoTest` en `src/test/java/com/formula11/unit/model/mercado/ReservasMercadoTest.java`: `Cuenta.reservar/liberar/debitarReservado/getSaldoDisponible`, `debitar` contra lo disponible, `Tenencia.reservar/liberar/entregarReservados/getDisponible`, `vender` contra lo disponible; nunca negativos ni reservado mayor al total; sin reservas, disponible = total.
- [X] T003 [P] Test unitario `OfertaTest` en `src/test/java/com/formula11/unit/model/mercado/OfertaTest.java`: creación válida e inválida, `precioEnBanda` (bordes 50% y 150%), aceptación parcial y total, aceptar más que la pendiente, aceptar o cancelar cerrada, `importe` con 4 decimales.
- [X] T004 Migración `src/main/resources/db/migration/V40__crear_ofertas.sql` con la tabla `ofertas`, sus `CHECK` y los índices de [data-model.md](data-model.md).
- [X] T005 Migración `src/main/resources/db/migration/V41__agregar_reservas_mercado.sql`: `cuentas.saldo_reservado`, `tenencias.cantidad_reservada` y `transacciones.oferta_id` con sus restricciones e índice.
- [X] T006 [P] `Cuenta` y `Tenencia` con las reservas (hace pasar T002) en `src/main/java/com/formula11/model/mercado/`.
- [X] T007 [P] `Oferta` y `OfertaCerradaException` (hace pasar T003) en `src/main/java/com/formula11/model/mercado/Oferta.java` y `model/excepciones/OfertaCerradaException.java`.
- [X] T008 `Transaccion`: campo `ofertaId` y constructor con oferta; el constructor actual delega con `null`.
- [X] T009 `OfertaRepository` en `src/main/java/com/formula11/persistence/mercado/OfertaRepository.java`: `save`, `findById`, `findByIdForUpdate` (`PESSIMISTIC_WRITE`), `buscarAbiertas(jugadorId, tipo, Pageable)` y `buscarDeUsuario(usuarioId, estado, Pageable)` con `join fetch` de jugador y usuario.
- [X] T010 `MercadoService`: comparar contra `getSaldoDisponible()` en la compra y `getDisponible()` en la venta, con mensajes que mencionen lo reservado en ofertas.
- [X] T011 `GlobalExceptionHandler`: `OfertaCerradaException` → 409 y `OfertaAjenaException` (nueva, en `exception/`) → 403.

**Checkpoint**: `mvn -q compile` y los tests existentes de mercado pasan sin cambios.

---

## Phase 3: User Story 1 - Oferta de compra aceptada por otro usuario (P1) 🎯 MVP

**Goal**: A publica una oferta de compra con saldo reservado y B la acepta vendiendo sus tokens.

**Independent Test**: escenario 2 del [quickstart.md](quickstart.md).

### Tests for User Story 1 ⚠️

- [X] T012 [P] [US1] `OfertaServiceTest` en `src/test/java/com/formula11/unit/service/mercado/OfertaServiceTest.java` (Mockito, `Clock` fijo): publicar compra reserva el importe; sin saldo disponible → `OperacionNoValidaException`; precio fuera de banda → `OperacionNoValidaException`; jugador inexistente → `RecursoNoEncontradoException`; superusuario → `SuperusuarioNoOperaException`; aceptar una compra mueve créditos y tokens, guarda dos transacciones y dos auditorías y registra la métrica `P2P`; aceptar la propia → 422; aceptar más que la pendiente o cerrada → `ConflictoMercadoException`; quien acepta sin tokens disponibles → 422.
- [X] T013 [US1] `OfertaServiceIntegrationTest` en `src/test/java/com/formula11/integration/mercado/OfertaServiceIntegrationTest.java` (Testcontainers, perfil `test`): flujo completo de compra aceptada en dos partes; saldos, reservas, tenencias, precio promedio, estado, transacciones con `oferta_id` y contraparte, auditorías con `saldoUsuario`; suma de tokens del jugador = 100 y suma de saldos sin cambios; el portfolio de A y B muestra saldo y tenencias totales, con lo reservado incluido (FR-005).

### Implementation for User Story 1

- [X] T014 [US1] `PaginaOfertas` y `OfertaService.publicar` y `OfertaService.aceptar` en `src/main/java/com/formula11/service/mercado/`, con el orden de locks de research R4, snapshots de R3 y la métrica de R6.
- [X] T015 [P] [US1] DTOs `OfertaRequest`, `AceptarOfertaRequest` y `OfertaResponse` en `src/main/java/com/formula11/dto/mercado/`.
- [X] T016 [US1] `OfertaController` en `src/main/java/com/formula11/controller/mercado/OfertaController.java`: `POST /api/ofertas` y `POST /api/ofertas/{ofertaId}/aceptar`, con anotaciones de OpenAPI como `MercadoController`.
- [X] T017 [US1] `OperacionResponse.from`: contraparte = `superusuario` o el nombre del otro usuario; `TransaccionRepository.buscarHistorial` con `join fetch t.contraparte`.

**Checkpoint**: T012 y T013 en verde.

---

## Phase 4: User Story 2 - Oferta de venta comprada por otro usuario (P1)

**Goal**: B publica una oferta de venta con tokens reservados y A la compra.

**Independent Test**: escenario 4 del [quickstart.md](quickstart.md).

### Tests for User Story 2 ⚠️

- [X] T018 [P] [US2] Casos de venta en `OfertaServiceTest`: publicar venta reserva tokens; sin tokens disponibles → 422; aceptar una venta debita al comprador, entrega los reservados y acredita al vendedor; comprador sin saldo disponible → 422.
- [X] T019 [US2] Casos de venta en `OfertaServiceIntegrationTest`: con tokens reservados, vender al superusuario más que lo disponible → 422 (por `MercadoService`) y publicar otra venta sin disponible → 422; la compra de la oferta deja la oferta `COMPLETADA`.

### Implementation for User Story 2

- [X] T020 [US2] Ramas de venta en `OfertaService.publicar` y `OfertaService.aceptar` (si T014 no las cubrió).

**Checkpoint**: T018 y T019 en verde.

---

## Phase 5: User Story 3 - Ver el mercado y mis ofertas (P1)

**Goal**: listado de ofertas abiertas con filtros y orden por mejor precio, y listado propio.

**Independent Test**: escenarios 1 a 3 de la US3 de la spec.

### Tests for User Story 3 ⚠️

- [X] T021 [P] [US3] Casos de listado en `OfertaServiceIntegrationTest`: solo abiertas; filtros por jugador y tipo; orden por precio (venta ascendente, compra descendente) y antigüedad; "mis ofertas" con todos los estados y filtro por estado; superusuario pide sus ofertas → 403.

### Implementation for User Story 3

- [X] T022 [US3] `OfertaService.listarAbiertas` y `OfertaService.listarPropias`, con el `Sort` según el tipo.
- [X] T023 [US3] `OfertasPageResponse` y `GET /api/ofertas` y `GET /api/ofertas/mias` en `OfertaController`, con `page` y `size` validados como en `PortfolioController`; `propia` calculada con el usuario del JWT.

**Checkpoint**: T021 en verde.

---

## Phase 6: User Story 4 - Cancelar una oferta propia (P2)

**Goal**: cancelar libera solo lo pendiente.

### Tests for User Story 4 ⚠️

- [X] T024 [P] [US4] Casos de cancelación en `OfertaServiceTest`: compra y venta liberan lo pendiente; ajena → `OfertaAjenaException`; cerrada → `ConflictoMercadoException`; superusuario → 403.
- [X] T025 [US4] Caso de integración: aceptar en parte y cancelar; el reservado vuelve a 0 y el saldo y la tenencia quedan consistentes.

### Implementation for User Story 4

- [X] T026 [US4] `OfertaService.cancelar` y `DELETE /api/ofertas/{ofertaId}` en `OfertaController`.

---

## Phase 7: User Story 5 - Service reutilizable y concurrencia (P2)

### Tests for User Story 5 ⚠️

- [X] T027 [US5] `OfertaConcurrenciaIntegrationTest` en `src/test/java/com/formula11/integration/mercado/OfertaConcurrenciaIntegrationTest.java`, con el patrón de `MercadoConcurrenciaIntegrationTest`: dos usuarios aceptan a la vez una oferta de venta de 1 token; una sola aceptación; tokens del jugador = 100; saldos y reservas no negativos; 2 transacciones y 2 auditorías.
- [X] T028 [US5] Caso con `Clock` fijo en `OfertaServiceTest`: fechas de oferta, cierre, transacción y auditoría iguales al `Clock`.

---

## Phase 8: Polish & Cross-Cutting

- [X] T029 [P] `OfertaE2ETest` en `src/test/java/com/formula11/e2e/mercado/OfertaE2ETest.java` (MockMvc, perfil `e2e`): publicar, listar, aceptar parcial, cancelar y ver el historial de los dos con la contraparte; códigos 400, 401, 403, 404, 409 y 422 con el esquema `Error`.
- [X] T030 [P] Test unitario nuevo `SincronizacionLegacyOfertasTest` en `src/test/java/com/formula11/unit/service/jugadores/` (clase nueva, no tocar `SincronizacionServiceTest`): un legacy sin transacciones pero con ofertas no se borra; uno sin transacciones ni ofertas se borra como antes.
- [X] T030b `JugadorRepository.tieneOfertas` y `SincronizacionService` conserva los legacy con ofertas (research R8, FR-012a); hace pasar T030.
- [X] T031 [P] Postman: carpeta "Mercado P2P" con los cinco endpoints en `postman/formula11-registro-catalogo.json`.
- [X] T032 [P] README del backend: sección "Mercado P2P" (reglas, endpoints y reservas).
- [ ] T033 Correr `mvn verify` y anotar el resultado: deben pasar los tests existentes (baseline de T001) más los nuevos, y `ArquitecturaTest`.
  - Pendiente, por lo mismo que T001.
- [ ] T034 Recorrer el [quickstart.md](quickstart.md) con el perfil `local`.

---

## Dependencies & Execution Order

- Phase 2 bloquea todo. T006 y T007 dependen de T002 y T003 (tests primero).
- US1 (Phase 3) es el MVP. US2 reutiliza el service de US1. US3 y US4 dependen de que exista `OfertaService`.
- US5 y la Phase 8 van al final.

## Parallel Opportunities

- T002 y T003; T006 y T007; T015 con T014; T030, T031 y T032.

## Implementation Strategy

1. Phase 1 y 2 → checkpoint con los tests existentes en verde.
2. US1 → demo del caso que motivó la feature.
3. US2, US3, US4 → mercado completo.
4. US5 y Polish → concurrencia, E2E, documentación y `mvn verify`.
