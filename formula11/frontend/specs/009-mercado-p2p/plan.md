# Implementation Plan: Mercado P2P

**Branch**: `019-mercado-p2p` | **Date**: 2026-11-29 | **Spec**: [spec.md](./spec.md)
**Input**: Feature specification from `/specs/009-mercado-p2p/spec.md`

## Summary

Pantalla `/mercado` con tres pestañas (Comprar, Vender y Mis ofertas) y un panel "Publicar oferta" que se abre con un jugador elegido. Consume el contrato del backend 019 con tres hooks nuevos (`useOfertasAbiertas`, `useMisOfertas`, `useOperacionesP2P`), reutiliza `useMercado` para el precio de referencia, el saldo y los tokens, y suma accesos desde el menú, el detalle del jugador y el encabezado. El historial marca las operaciones P2P.

## Technical Context

**Language/Version**: JavaScript ES modules, React 19, Vite 8.
**Primary Dependencies**: React Router 7; MSW 2, Vitest, React Testing Library y user-event. Sin dependencias nuevas.
**Storage**: N/A (sesión existente).
**Testing**: Vitest + RTL + MSW con `server.use(...)` por caso; `npm test`, `npm run lint`, `npm run build`.
**Project Type**: SPA.
**Constraints**: toda llamada pasa por `solicitarProtegida`; no se modifican tests existentes; MSW tiene `onUnhandledRequest: 'error'`, así que las pantallas existentes no suman llamadas (el detalle solo suma un link).
**Scale/Scope**: 1 página con pestañas, 3 componentes, 4 hooks, 1 módulo de helpers.

## Constitution Check

- **I. Fidelidad visual**: PASS. Reutiliza `screen`, `catalog-content`, `player-card`, `ranking-table`, `filter-chip`, `btn` y `market-form`. Las pestañas usan la tipografía de títulos y el dorado del mockup.
- **II. Contratos del backend como autoridad**: PASS con excepción documentada. La fuente es `backend/specs/019-mercado-p2p/contracts/openapi-p2p.yaml`, de una feature de la entrega 3 que la constitución v1.1.0 todavía no nombra. Sigue las convenciones del 005 y reutiliza sus esquemas.
- **III. Capas**: PASS. Página → componentes → hooks → `clienteApi`; `ofertas.js` normaliza y valida.
- **IV. Validación, seguridad y trazabilidad**: PASS. Validaciones iguales al DTO, errores con `correlationId`, `401` limpia la sesión.
- **V. Calidad accesible**: PASS. Pestañas con roles ARIA y flechas, tablas con `caption`, labels asociados, Esc vuelve al menú; tests de casos felices y de `401`, `403`, `409`, `422` y vacíos.

## Project Structure

```text
frontend/
├── src/api/endpoints.js                         (modificado: ofertas)
├── src/components/ofertas/
│   ├── ofertas.js                               (nuevo: normalización, validaciones, textos y pestañas)
│   ├── FormularioOferta.jsx                     (nuevo)
│   ├── TablaOfertas.jsx                         (nuevo: aceptar en la fila)
│   └── TablaMisOfertas.jsx                      (nuevo: cancelar)
├── src/hooks/
│   ├── useOfertasAbiertas.js                    (nuevo)
│   ├── useMisOfertas.js                         (nuevo)
│   ├── useOperacionesP2P.js                     (nuevo)
│   └── useJugador.js                            (nuevo: nombre del jugador elegido)
├── src/pages/MercadoP2PPage.jsx                 (nuevo: pestañas y panel Publicar)
├── src/router/AppRouter.jsx                     (modificado: /mercado)
├── src/components/navegacion/MenuPrincipal.jsx  (modificado: "Mercado P2P")
├── src/components/navegacion/Encabezado.jsx     (modificado: breadcrumb)
├── src/pages/DetalleJugadorPage.jsx             (modificado: link "Ofertas P2P")
├── src/components/historial/TablaHistorial.jsx  (modificado: marca "(P2P)")
├── src/styles/screens.css                       (modificado: pestañas y tablas)
└── tests/
    ├── components/ofertas.test.js               (nuevo)
    ├── pages/mercadoP2PSoporte.jsx              (nuevo: datos y handlers compartidos)
    ├── pages/mercadoP2P.test.jsx                (nuevo)
    └── pages/mercadoP2PAccesos.test.jsx         (nuevo)
```

## Decisiones (detalle en [research.md](research.md))

- Pestañas en una sola pantalla, sin "Todas" (R1).
- Publicar en un panel que se abre solo con jugador elegido (R2).
- Solo se monta la pestaña abierta; refresco por `version` (R3).
- Marca P2P en el historial por la contraparte (R4).

## Complexity Tracking

| Excepción | Por qué | Alternativa descartada |
|---|---|---|
| Contrato fuera del 005 (principio II) | La feature es de la entrega 3 y su contrato lo define el backend 019 | Agregar las rutas al contrato 005, que es de la Entrega 2 |
