---
description: "Tareas para implementar las métricas avanzadas"
---

# Tasks: Métricas avanzadas

**Input**: Documentos de diseño en `specs/017-metricas-avanzadas/`

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/metricas-avanzadas.md](contracts/metricas-avanzadas.md), [quickstart.md](quickstart.md)

**Tests**: Se incluyen. La consigna pide tests de integración y la constitución (punto 6) pide unit, integración y E2E. En cada historia los tests se escriben primero.

**Organization**: Una fase base con el endpoint, el período y la seguridad. Después, una fase por historia, en orden de prioridad. Cada historia suma un bloque al tablero.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: se puede hacer en paralelo (otro archivo, sin depender de tareas pendientes).
- **[Story]**: historia de la spec (US1 a US4).

## Path Conventions

- Todo se ejecuta desde `formula11/backend`.
- Código: `src/main/java/com/formula11/{controller,dto,service,persistence}/metricas/`.
- Tests: `src/test/java/com/formula11/{unit/service/metricas,integration/metricas,e2e/metricas}/`.

## Restricciones

- No modificar ni borrar tests existentes (constitución, punto 6).
- Sin migraciones ni dependencias nuevas.
- No tocar `TransaccionRepository`, `CotizacionRepository`, `CuentaRepository` ni `SecurityConfig` (research R1 y R8).
- En `SenalRepository` y `SenalService`, solo cambios aditivos (US4).
- Respetar `ArquitecturaTest`: el controller solo usa el service, el repositorio solo lo usa el service y `service/metricas` no depende de `service/cotizaciones`.
- Commits con prefijo `017` y sin coautoría.

---

## Phase 1: Setup

- [X] T001 Registrar el baseline: correr `mvn verify` y anotarlo debajo de esta tarea. Se espera 459 tests y 0 fallas en `entrega3-metricas-avanzadas` recién creada desde `dev`.
  - Baseline 2026-11-30 sobre `dev` (bc29db4): 459 tests, 0 fallas, 0 errores (con Docker andando).

---

## Phase 2: Foundational (endpoint, período y seguridad)

**Purpose**: el endpoint responde con un tablero vacío, valida el período y solo lo ve el superusuario. Bloquea todas las historias.

### Tests ⚠️

- [X] T002 [P] `PeriodoMetricasTest` en `src/test/java/com/formula11/unit/model/metricas/PeriodoMetricasTest.java`:
  - sin fechas, `hasta` es hoy y `desde` es `hasta − 29`;
  - solo `hasta` o solo `desde` completa la otra;
  - `desde > hasta` y 367 días lanzan `IllegalArgumentException` con los mensajes del contrato, y 366 días pasa;
  - la agrupación acepta `dia`, `DIA` y `semana`, por defecto `DIA`, y `mes` lanza;
  - `inicioInstante()` y `finInstanteExclusivo()` en la zona de Buenos Aires (por ejemplo, 2026-11-01 → `2026-11-01T03:00:00Z`);
  - `unidad()` es `day` o `week`.
- [X] T003 [P] `MetricasAvanzadasE2ETest` en `src/test/java/com/formula11/e2e/metricas/MetricasAvanzadasE2ETest.java` (`@SpringBootTest` + `@AutoConfigureMockMvc`, perfil `e2e`, contenedor propio):
  - sin sesión → 401 con `mensaje`;
  - usuario común → 403;
  - superusuario → 200 con `periodo`, `volumen`, `jugadoresMasNegociados`, `mayoresSubas`, `mayoresBajas`, `usuarios`, `rankingPortfolios` y `aciertosSenales`;
  - `desde > hasta` → 400 con el mensaje del contrato;
  - `agrupacion=mes` → 400;
  - `desde=2026-13-01` → 400.

### Implementation

- [X] T004 [P] Record `PeriodoMetricas` con el enum anidado `Agrupacion { DIA, SEMANA }` y la fábrica `de(LocalDate desde, LocalDate hasta, String agrupacion, LocalDate hoy)`, en `src/main/java/com/formula11/model/metricas/PeriodoMetricas.java` (en `model` porque lo usan `persistence`, `service` y `dto`; los instantes reciben la zona). Las reglas y los derivados están en [data-model.md](data-model.md).
- [X] T005 [P] Records del resultado en `src/main/java/com/formula11/model/metricas/MetricasAvanzadasResultado.java`: `VolumenPeriodo`, `JugadorNegociado`, `VariacionCotizacion`, `UsuariosActivos`, `PortfolioRanking` y `AciertosSenales`, anidados ([data-model.md](data-model.md)).
- [X] T006 [P] `MetricasAvanzadasRepository` en `src/main/java/com/formula11/persistence/metricas/MetricasAvanzadasRepository.java` (`@Repository`, recibe `NamedParameterJdbcTemplate`), con un javadoc que explique la regla de operación: `oferta_id IS NULL OR tipo = 'COMPRA'`. Los métodos se agregan en cada historia.
- [X] T007 `MetricasAvanzadasService` en `src/main/java/com/formula11/service/metricas/MetricasAvanzadasService.java` (`@Service`, `@Transactional(readOnly = true)`, recibe el repositorio, `SenalService` y `Clock`). `calcular(desde, hasta, agrupacion)`:
  - arma `PeriodoMetricas` con hoy en `ClockConfig.ZONA_NEGOCIO`;
  - devuelve un `MetricasAvanzadasResultado` con listas vacías y ceros, que se llenan en cada historia;
  - loguea `metricas_avanzadas desde={} hasta={} agrupacion={} duracionMs={}`.

  Depende de T004 a T006.
- [X] T008 `MetricasAvanzadasResponse` en `src/main/java/com/formula11/dto/metricas/MetricasAvanzadasResponse.java`, con records anidados y `from(MetricasAvanzadasResultado)`. La forma JSON es la del contrato: `superusuario` y `p2p` como objetos `{operaciones, monto}` en cada fila de `volumen`. Depende de T005.
- [X] T009 `MetricasAvanzadasController` en `src/main/java/com/formula11/controller/metricas/MetricasAvanzadasController.java`:
  - `@RestController`, `@RequestMapping("/api/metricas/avanzadas")`, `@PreAuthorize("hasRole('SUPERUSUARIO')")` y `@Tag`;
  - `GET` con `@RequestParam(required = false) @DateTimeFormat(iso = DATE) LocalDate desde, hasta` y `String agrupacion`;
  - `@Operation` con la descripción de los bloques.

  Depende de T007 y T008.
- [X] T010 Correr T002 y T003, más `ArquitecturaTest`, y dejarlos en verde.

**Checkpoint**: el endpoint existe y está protegido; el tablero sale vacío.

---

## Phase 3: User Story 1 - Volumen operado por período y por canal (Priority: P1) 🎯 MVP

**Goal**: el bloque `volumen` con una fila por día o semana, con la cantidad y el monto de cada canal.

**Independent Test**: con operaciones del superusuario y P2P cargadas en días conocidos, el volumen de cada canal coincide y la operación P2P cuenta una vez.

### Tests ⚠️

- [X] T011 [US1] `MetricasAvanzadasRepositoryIntegrationTest` en `src/test/java/com/formula11/integration/metricas/MetricasAvanzadasRepositoryIntegrationTest.java` (`@SpringBootTest`, perfil `test`, contenedor propio con `@Container` y `@DynamicPropertySource`). Un `@BeforeEach` carga con `JdbcTemplate`:
  - el superusuario existe; se crean 3 usuarios con cuenta, 3 jugadores y 1 oferta;
  - transacciones de prueba: 2 compras al superusuario el 2026-11-02; 1 operación P2P (COMPRA más VENTA con `oferta_id`) el 2026-11-02; 1 venta al superusuario el 2026-11-04 a las 23:30 de Buenos Aires (02:30 UTC del 5).

  Casos de `volumen`:
  - diario del 2026-11-01 al 2026-11-05: 5 filas; el 2 con superusuario = 2 y P2P = 1, con sus montos; el 4 con la venta (no el 5); el 1, el 3 y el 5 en cero;
  - semanal del 2026-11-02 al 2026-11-15: 2 filas con lunes 2026-11-02 y 2026-11-09, y la primera suma las 4 operaciones;
  - un período sin operaciones: todas las filas en cero.

  Borra lo que cargó al final, o usa la base propia del contenedor.
- [X] T012 [P] [US1] `MetricasAvanzadasServiceTest` en `src/test/java/com/formula11/unit/service/metricas/MetricasAvanzadasServiceTest.java`, con el repositorio, `SenalService` y un `Clock` fijo: `calcular(null, null, null)` pide el volumen con el período por defecto y lo pone en el resultado.

### Implementation

- [X] T013 [US1] `List<VolumenPeriodo> volumen(PeriodoMetricas)` en `MetricasAvanzadasRepository`: `generate_series` de períodos, `LEFT JOIN` a las operaciones del período agrupadas con `date_trunc(:unidad, t.fecha AT TIME ZONE 'America/Argentina/Buenos_Aires')`, y `count/sum ... FILTER` por canal (research R2 y R4). La zona sale de `ClockConfig.ZONA_NEGOCIO.getId()` como parámetro.
- [X] T014 [US1] Usar `volumen` en `MetricasAvanzadasService.calcular`.
- [X] T015 [US1] Correr T011 y T012 y dejarlos en verde. Sumar al E2E (T003) un caso con una compra por HTTP: la fila de hoy tiene `superusuario.operaciones = 1`.

**Checkpoint**: el MVP de la feature: volumen por canal.

---

## Phase 4: User Story 2 - Jugadores más negociados y variación de cotización (Priority: P1)

**Goal**: los bloques `jugadoresMasNegociados`, `mayoresSubas` y `mayoresBajas`.

**Independent Test**: con operaciones sobre tres jugadores y cotizaciones de la estrategia activa en dos fechas, el orden de los tres tops es el esperado.

### Tests ⚠️

- [X] T016 [US2] Sumar a `MetricasAvanzadasRepositoryIntegrationTest` (clase nueva de esta feature):
  - negociados: el jugador de la P2P cuenta sus tokens una vez; el orden es por tokens y después por monto; se ven `operaciones` y `monto`; con 12 jugadores operados devuelve 10;
  - variaciones: cotizaciones de la estrategia activa el 2026-10-26 y el 2026-11-02 para tres jugadores (+25 %, −10 %, sin cambio) y una cotización de otra estrategia que no tiene que contar.
    - Del 2026-10-28 al 2026-11-05: subas = [+25 %] y bajas = [−10 %], con precio inicial y final.
    - Un jugador sin cotización al inicio no aparece.
    - Con un período en el que inicio y fin son la misma fecha, las dos listas quedan vacías.

### Implementation

- [X] T017 [US2] `List<JugadorNegociado> jugadoresMasNegociados(PeriodoMetricas)` en `MetricasAvanzadasRepository`: `GROUP BY` jugador con la regla de operación, `ORDER BY tokens DESC, monto DESC, j.id LIMIT 10`.
- [X] T018 [US2] `List<VariacionCotizacion> variaciones(PeriodoMetricas, boolean subas)` en `MetricasAvanzadasRepository`, con la consulta de research R5. Sin estrategia activa, devuelve una lista vacía.
- [X] T019 [US2] Usar los tres en `MetricasAvanzadasService.calcular` y sumar a `MetricasAvanzadasServiceTest` que se piden y se ubican bien.
- [X] T020 [US2] Correr T016 y T019 y dejarlos en verde.

---

## Phase 5: User Story 3 - Usuarios activos y ranking por valor de portfolio (Priority: P2)

**Goal**: los bloques `usuarios` y `rankingPortfolios`.

**Independent Test**: los activos cuentan a los usuarios que operaron en el período, una vez cada uno y sin el superusuario; el ranking coincide con el portfolio de cada usuario.

### Tests ⚠️

- [X] T021 [US3] Sumar a `MetricasAvanzadasRepositoryIntegrationTest`:
  - activos: con los datos del `@BeforeEach`, los dos lados de la P2P y el comprador al superusuario cuentan una vez cada uno; un usuario sin operaciones en el período no cuenta; el superusuario no cuenta; `registrados` es la cantidad de usuarios con rol `USUARIO`.
  - ranking:
    - tenencias de dos usuarios valuadas con la última cotización de la estrategia activa en o antes de hoy;
    - un jugador sin cotización vale 1;
    - el orden es por `valorTotal = saldo + valorTenencias`;
    - el superusuario no aparece;
    - con 12 usuarios devuelve 10, con `posicion` de 1 a 10.
- [X] T022 [US3] `RankingPortfolioIntegrationTest` en `src/test/java/com/formula11/integration/metricas/RankingPortfolioIntegrationTest.java` (contenedor propio): para dos usuarios con tenencias reales, `valorTenencias` y `saldo` del ranking coinciden con `PortfolioService.portfolio(...)` (riesgo de redondeo del plan).

### Implementation

- [X] T023 [US3] `UsuariosActivos usuariosActivos(PeriodoMetricas)` en `MetricasAvanzadasRepository`: `count(DISTINCT t.usuario_id)` unido a `usuarios` con `rol = 'USUARIO'` en el período, y `count(*)` de usuarios con `rol = 'USUARIO'`, en una consulta.
- [X] T024 [US3] `List<PortfolioRanking> rankingPortfolios(LocalDate hoy)` en `MetricasAvanzadasRepository`, con la consulta de research R6: `DISTINCT ON` para el precio vigente, `round(cantidad * coalesce(precio, 1), 4)` por posición, `LIMIT 10` y `posicion` con `row_number()`.
- [X] T025 [US3] Usarlos en `MetricasAvanzadasService.calcular`. El ranking va con el hoy del `Clock` y no depende del período. Sumar el caso a `MetricasAvanzadasServiceTest`.
- [X] T026 [US3] Correr T021, T022 y T025 y dejarlos en verde.

---

## Phase 6: User Story 4 - Porcentaje de aciertos de las señales (Priority: P3)

**Goal**: el bloque `aciertosSenales` con el filtro del período.

**Independent Test**: con señales en dos semanas, un período que incluye solo una da el porcentaje de esa semana; sin filtro coincide con el panel de aciertos.

### Tests ⚠️

- [X] T027 [US4] `SenalAciertosFiltradosIntegrationTest` en `src/test/java/com/formula11/integration/senales/SenalAciertosFiltradosIntegrationTest.java` (contenedor propio). Carga señales en dos semanas, con cotizaciones de esa semana y de la siguiente para la estrategia de las señales, y verifica:
  - `aciertos(desde, hasta)` con un período que cubre una semana mide solo esa;
  - `aciertos(null, null)` es igual a `aciertos()` (SC-004).
- [X] T028 [P] [US4] Sumar a `MetricasAvanzadasServiceTest`: con un `MedidorAciertos.Resultado` armado a mano (dos semanas medidas), `aciertosSenales` trae la tasa, la diferencia y `senalesEvaluadas` igual a la suma de las semanas. Sin semanas, todo en 0.

### Implementation

- [X] T029 [US4] En `src/main/java/com/formula11/persistence/senales/SenalRepository.java`, agregar `List<Senal> findByFechaBetween(LocalDate desde, LocalDate hasta);`.
- [X] T030 [US4] En `src/main/java/com/formula11/service/senales/SenalService.java`, agregar `aciertos(LocalDate desde, LocalDate hasta)`: usa `findByFechaBetween`, o `findAll` si los dos son `null`, y mantiene el resto del cálculo. `aciertos()` pasa a llamar a `aciertos(null, null)`.
- [X] T031 [US4] Usar `senalService.aciertos(periodo.desde(), periodo.hasta())` en `MetricasAvanzadasService.calcular`.
- [X] T032 [US4] Correr T027 y T028, y los tests existentes de señales (`SenalIntegrationTest`, `SenalE2ETest` y los unit de `SenalService`), y dejarlos en verde.

**Checkpoint**: el tablero completo.

---

## Phase 7: Polish & Cross-Cutting Concerns

- [X] T033 Correr `mvn verify` completo y compararlo con el baseline de T001 (SC-005).
  - 2026-11-30: 494 tests, 0 fallas, 0 errores (459 del baseline + 35 nuevos de la 017).
- [X] T034 [P] En `postman/formula11-registro-catalogo.json`, agregar "Metricas avanzadas (superusuario)" con `desde`, `hasta` y `agrupacion` como query, siguiendo la convención de la colección.
- [X] T035 [P] En `README.md`, sumar a "Observabilidad" un párrafo sobre `GET /api/metricas/avanzadas`: qué bloques trae y que es solo para el superusuario.
- [X] T036 Seguir [quickstart.md](quickstart.md) con el perfil `local` contra un Postgres descartable (incluida una operación P2P real) y anotar el resultado debajo de esta tarea.
  - 2026-11-30: demo1 publicó una venta y demo2 la aceptó; además, demo1 compró al superusuario.
    - En el día de hoy: `superusuario.operaciones` = 1 y `p2p.operaciones` = 1. La operación P2P contó una vez, aunque dejó dos transacciones.
    - El jugador apareció en `jugadoresMasNegociados` y hubo 2 usuarios activos de 4 registrados.
    - El `valorTotal` de demo1 en el ranking (100.0000) coincidió con el saldo más las tenencias de su portfolio.
    - Con `agrupacion=semana`, las filas arrancaron en lunes.
    - Con el token de demo1 dio 403, y con el período invertido y con `agrupacion=mes`, 400.
- [X] T037 Preparar la descripción del PR contra `dev` con la línea de "Release notes" del [plan.md](plan.md).

---

## Dependencies & Execution Order

```text
T001 → Foundational (T002–T010) → US1 (T011–T015) → US2 (T016–T020) → US3 (T021–T026) → US4 (T027–T032) → Polish (T033–T037)
```

- **Foundational** bloquea todo: endpoint, período, service, respuesta y seguridad.
- **US1, US2 y US3** suman métodos al mismo repositorio y al mismo test de integración, así que van en orden para no pisarse. No dependen entre sí en lógica.
- **US4** es independiente del repositorio (toca `SenalRepository` y `SenalService`); se podría hacer en paralelo con US2 y US3.
- Dentro de cada historia: tests → implementación → correr tests.

## Parallel Example: Foundational

```text
En paralelo: T002 PeriodoMetricasTest, T003 MetricasAvanzadasE2ETest, T004 PeriodoMetricas, T005 records del resultado, T006 repositorio
Después:     T007 service → T008 response → T009 controller
```

## Parallel Example: User Story 4

```text
En paralelo: T027 SenalAciertosFiltradosIntegrationTest, T028 caso del service, T029 SenalRepository
Después:     T030 SenalService → T031 service del tablero
```

## Implementation Strategy

1. **Base**: el endpoint protegido y validado, con el tablero vacío.
2. **MVP (US1)**: el volumen por canal, que es lo que más depende del P2P.
3. **US2 y US3**: los tops y los usuarios; el tablero ya cubre la consigna salvo los aciertos.
4. **US4**: los aciertos con filtro.
5. **Polish**: suite completa, Postman, README, quickstart y PR.

Un commit por fase, con prefijo `017` y sin coautoría.
