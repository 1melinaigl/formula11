---
description: "Tareas para la pantalla de métricas avanzadas"
---

# Tasks: Pantalla de métricas avanzadas

**Input**: Documentos de diseño en `specs/010-metricas-avanzadas/`

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/consumo-metricas-avanzadas.md](contracts/consumo-metricas-avanzadas.md), [quickstart.md](quickstart.md)

**Tests**: Se incluyen (constitución, principio V). En cada historia, los tests se escriben primero.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: se puede hacer en paralelo (otro archivo, sin depender de tareas pendientes).
- **[Story]**: historia de la spec (US1 a US4).

## Restricciones

- Todo desde `formula11/frontend`.
- No modificar ni borrar tests existentes.
- Sin dependencias nuevas.
- Commits con prefijo `010` y sin coautoría.

---

## Phase 1: Setup

- [X] T001 Registrar el baseline: `npm run lint`, `npm test` y `npm run build`, anotados debajo de esta tarea.
  - 2026-11-30 sobre `entrega3-metricas-avanzadas` (con `dev` en bc29db4): lint OK y build OK. Tests: 193 de 194 en verde. Falla uno que viene de `dev`: `mercadoP2P.test.jsx` > "muestra el 409 con su correlationId, no envía dos veces...", porque el doble click envía dos veces la aceptación. No es de esta feature.

---

## Phase 2: Foundational

- [X] T002 [P] `tests/components/metricas.test.js`:
  - `normalizarMetricas(null)` da un tablero vacío; con datos, convierte montos a número y completa listas ausentes;
  - `totalesPorCanal` suma operaciones y montos;
  - `filasGrafico` arma etiquetas cortas;
  - `hayOperaciones` es falso si todo está en cero;
  - `consultaMetricas` omite los vacíos.
- [X] T003 [P] `src/components/metricas/metricas.js`: `normalizarMetricas`, `totalesPorCanal`, `filasGrafico`, `hayOperaciones` y `consultaMetricas({ desde, hasta, agrupacion })` ([data-model.md](data-model.md)).
- [X] T004 `endpoints.metricasAvanzadas(filtros)` en `src/api/endpoints.js`, con un comentario que cite el contrato del backend 017.
- [X] T005 `src/hooks/useMetricasAvanzadas.js` (research R2): pide al montar si `habilitado`, expone `aplicar(filtros)` y `reintentar()`, y conserva los datos si falla un pedido posterior.
- [X] T006 Ruta `/metricas` en `src/router/AppRouter.jsx` con carga diferida de `MetricasAvanzadasPage`, que al principio solo muestra el título y los estados de acceso.

**Checkpoint**: la ruta existe; T002 en verde.

---

## Phase 3: User Story 1 - Ver el tablero del último mes (P1) 🎯 MVP

### Tests ⚠️

- [X] T007 [US1] `tests/pages/metricasAvanzadas.test.jsx`:
  - el superusuario ve "Métricas avanzadas" en el menú y llega a `/metricas`;
  - la carga inicial pide sin query y muestra el período ("01/11/2026 al 30/11/2026"), los tiles (operaciones y monto por canal, usuarios activos "3 de 5") y la tabla accesible del gráfico con una fila por día;
  - un período sin operaciones muestra "Sin operaciones en el período".

### Implementation

- [X] T008 [P] [US1] `src/components/metricas/ResumenMetricas.jsx`: tiles `quote-summary` con los totales por canal y los usuarios activos.
- [X] T009 [P] [US1] `src/components/metricas/GraficoVolumen.jsx`: `figure` con barras apiladas de recharts (superusuario y P2P), leyenda y tooltip con `estiloGraficos`, más una tabla `visually-hidden`. Si no hay operaciones, `EstadoVacio`.
- [X] T010 [US1] Ítem "Métricas avanzadas" en `src/components/navegacion/MenuPrincipal.jsx`, solo para `SUPERUSUARIO`, que navega a `/metricas`.
- [X] T011 [US1] `src/pages/MetricasAvanzadasPage.jsx`: título, período, resumen y gráfico con `useMetricasAvanzadas`, estados de carga y error, y `Escape` para volver al menú.
- [X] T012 [US1] Correr T007 y dejarlo en verde.

---

## Phase 4: User Story 2 - Elegir el período y la agrupación (P1)

### Tests ⚠️

- [X] T013 [US2] Sumar a `tests/pages/metricasAvanzadas.test.jsx`:
  - completar Desde y Hasta, elegir Semana y Aplicar pide `?desde=…&hasta=…&agrupacion=semana` y muestra el período nuevo;
  - los campos se completan con el período devuelto;
  - un 400 muestra el mensaje y el `correlationId`, y los tiles anteriores siguen visibles;
  - durante el pedido, "Aplicar" está deshabilitado.

### Implementation

- [X] T014 [US2] `src/components/metricas/FiltrosMetricas.jsx`: `form` con dos `input type="date"` con label, los chips Día y Semana con `aria-pressed` y el botón "Aplicar".
- [X] T015 [US2] Usar los filtros en la página: se sincronizan con `metricas.periodo` en cada respuesta y llaman a `aplicar`.
- [X] T016 [US2] Correr T013 y dejarlo en verde.

---

## Phase 5: User Story 3 - Tops, ranking y aciertos (P2)

### Tests ⚠️

- [X] T017 [US3] Sumar a `tests/pages/metricasAvanzadas.test.jsx`:
  - las tablas muestran sus filas (negociados con link al jugador, subas y bajas con su variación, ranking con posición y total) y el resumen de aciertos;
  - con bloques vacíos, cada sección muestra su estado vacío.

### Implementation

- [X] T018 [P] [US3] `src/components/metricas/TablaNegociados.jsx`.
- [X] T019 [P] [US3] `src/components/metricas/TablaVariaciones.jsx` (subas y bajas, con `quote-change`).
- [X] T020 [P] [US3] `src/components/metricas/TablaRanking.jsx`.
- [X] T021 [P] [US3] `src/components/metricas/ResumenAciertos.jsx`.
- [X] T022 [US3] Grilla de secciones en la página y estilos en `src/index.css`: grilla de dos columnas que pasa a una por debajo de 760px, barra de filtros, y columnas que se ocultan en mobile.
- [X] T023 [US3] Correr T017 y dejarlo en verde.

---

## Phase 6: User Story 4 - Acceso solo para el superusuario (P2)

### Tests ⚠️

- [X] T024 [US4] Sumar a `tests/pages/metricasAvanzadas.test.jsx`:
  - usuario común y sin sesión no ven el ítem del menú;
  - el usuario común en `/metricas` ve el aviso y no se hace ningún pedido;
  - sin sesión, ve el acceso denegado;
  - un 401 limpia la sesión;
  - un 403 muestra su mensaje;
  - un 500 muestra el error y "Reintentar" vuelve a pedir.

### Implementation

- [X] T025 [US4] Estados de acceso en la página: `AccesoDenegadoPage`, el aviso de usuario común con `habilitado: false` y el botón "Reintentar" en el error.
- [X] T026 [US4] Correr T024 y dejarlo en verde.

---

## Phase 7: Polish

- [X] T027 `npm run lint`, `npm test` y `npm run build` sin errores; comparar con el baseline de T001.
  - Lint y build OK. Tests: 210 de 211 en verde (17 nuevos); el único que falla es el mismo del baseline.
- [X] T028 Revisión visual contra el backend real ([quickstart.md](quickstart.md)), en escritorio y con menos de 760px.
  - 2026-11-30, con el backend `local` contra un Postgres descartable y operaciones P2P reales: los tiles, el gráfico apilado, las tablas y los estados vacíos quedan con el estilo de las demás pantallas. En 375px, los tiles y las tablas pasan a una columna y se ocultan las columnas secundarias.
- [X] T029 Línea en el README del front, si lista las pantallas, y la línea de "Release notes" del [plan.md](plan.md) para el PR.
  - El README del front es el de la plantilla de Vite y no lista pantallas; la línea de release notes va en el PR.

---

## Dependencies & Execution Order

```text
T001 → Foundational (T002–T006) → US1 (T007–T012) → US2 (T013–T016) → US3 (T017–T023) → US4 (T024–T026) → Polish (T027–T029)
```

Las historias comparten la página y el archivo de test, así que van en orden. Dentro de US1 y US3, los componentes [P] son archivos distintos.
