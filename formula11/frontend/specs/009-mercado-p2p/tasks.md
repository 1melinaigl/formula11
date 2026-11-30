---
description: "Tareas del frontend del mercado P2P"
---

# Tasks: Mercado P2P (frontend)

**Input**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/frontend-api.md](contracts/frontend-api.md)

**Tests**: se incluyen y se escriben primero (constitución, principio V). No se modifican tests existentes.

## Format: `[ID] [P?] [Story] Description`

## Phase 1: Setup

- [ ] T001 Registrar el baseline de `npm test`, `npm run lint` y `npm run build`.

## Phase 2: Foundational

- [X] T002 [P] `tests/components/ofertas.test.js`: normalización, consultas, `rangoPrecio`, orden de `validarOferta`, `validarAceptacion` y textos.
- [X] T003 `src/components/ofertas/ofertas.js`, con `PESTANAS_MERCADO` (hace pasar T002).
- [X] T004 `src/api/endpoints.js`: `ofertas`, `misOfertas`, `oferta(id)`, `aceptarOferta(id)`.
- [X] T005 [P] Hooks `useOfertasAbiertas` y `useMisOfertas` (sobre `useConsultaPaginada`, con `refrescar`), `useOperacionesP2P` (sin doble envío) y `useJugador`.
- [X] T006 [P] `tests/pages/mercadoP2PSoporte.jsx` con los datos y handlers MSW compartidos.

## Phase 3: User Story 1 - Comprar y vender desde las pestañas (P1) 🎯 MVP

- [X] T007 [US1] `tests/pages/mercadoP2P.test.jsx`: pestaña inicial, "Tuya", flechas, aceptar parcial, cantidad mayor a la pendiente, doble envío, `409` con refresco y vista sin jugador.
- [X] T008 [US1] `TablaOfertas.jsx` con la aceptación en la fila.
- [X] T009 [US1] `MercadoP2PPage.jsx` con las pestañas y la ruta `/mercado`.

## Phase 4: User Story 2 - Publicar (P1)

- [X] T010 [US2] Casos en `mercadoP2P.test.jsx`: abrir el panel, rango, validación, cuerpo del contrato, cierre y paso a Mis ofertas, `422` y "Cerrar".
- [X] T011 [US2] `FormularioOferta.jsx` y el panel Publicar en la página.

## Phase 5: User Story 3 - Mis ofertas (P2)

- [X] T012 [US3] Caso en `mercadoP2P.test.jsx`: cancelar, sin botón en las cerradas y filtro por estado.
- [X] T013 [US3] `TablaMisOfertas.jsx` y la pestaña Mis ofertas.

## Phase 6: User Story 4 - Accesos (P2)

- [X] T014 [US4] `tests/pages/mercadoP2PAccesos.test.jsx`: menú y encabezado, superusuario, sin sesión, link del detalle y marca del historial.
- [X] T015 [US4] `MenuPrincipal.jsx`, `Encabezado.jsx`, `DetalleJugadorPage.jsx` y `TablaHistorial.jsx`.

## Phase 7: Polish

- [X] T016 [P] Estilos de las pestañas y las tablas en `src/styles/screens.css`.
- [ ] T017 Correr `npm test`, `npm run lint` y `npm run build`.
- [ ] T018 Recorrer el [quickstart.md](quickstart.md) contra el backend de la 019.

## Dependencies

Phase 2 bloquea todo; US1 es el MVP; US2 a US4 dependen de la página de US1.
